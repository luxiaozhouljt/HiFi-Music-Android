package com.luxiaozhouljt.hifimusic.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.luxiaozhouljt.hifimusic.core.model.AlbumGroup
import com.luxiaozhouljt.hifimusic.core.model.ArtistGroup
import com.luxiaozhouljt.hifimusic.core.model.AudioQualityInfo
import com.luxiaozhouljt.hifimusic.core.model.AudioQualityTier
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

/**
 * Fluid blurred cover backdrop with dynamic Palette ambient glow layered over deep obsidian.
 */
@Composable
fun FluidCoverBackdrop(
    artworkUri: String?,
    ambientColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedAmbient by animateColorAsState(
        targetValue = ambientColor,
        animationSpec = tween(durationMillis = 750),
        label = "fluidAmbient"
    )

    Box(modifier = modifier.background(VinylColors.ObsidianBg)) {
        if (!artworkUri.isNullOrBlank()) {
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier
                    .fillMaxSize()
                    .blur(64.dp)
                    .alpha(0.32f)
            } else {
                Modifier
                    .fillMaxSize()
                    .alpha(0.14f)
            }
            AsyncImage(
                model = artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = blurModifier
            )
        }

        // Layered atmospheric obsidian + cover color bloom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            animatedAmbient.copy(alpha = 0.44f),
                            animatedAmbient.copy(alpha = 0.16f),
                            VinylColors.ObsidianBg.copy(alpha = 0.92f)
                        ),
                        center = Offset(500f, 380f),
                        radius = 1200f
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to VinylColors.ObsidianBg.copy(alpha = 0.35f),
                            0.45f to Color.Transparent,
                            0.85f to VinylColors.ObsidianBg.copy(alpha = 0.92f),
                            1.0f to VinylColors.ObsidianBg
                        )
                    )
                )
        )
    }
}

@Composable
fun QualityBadgePill(
    quality: AudioQualityInfo,
    modifier: Modifier = Modifier
) {
    val (bg, border, fg) = when (quality.tier) {
        AudioQualityTier.HI_RES -> Triple(
            VinylColors.AmberGold.copy(alpha = 0.18f),
            VinylColors.AmberGold.copy(alpha = 0.60f),
            VinylColors.ChampagneGold
        )
        AudioQualityTier.LOSSLESS_FLAC, AudioQualityTier.LOSSLESS_WAV -> Triple(
            VinylColors.LosslessEmerald.copy(alpha = 0.14f),
            VinylColors.LosslessEmerald.copy(alpha = 0.48f),
            VinylColors.LosslessEmerald
        )
        AudioQualityTier.HQ_320 -> Triple(
            VinylColors.ChampagneGold.copy(alpha = 0.11f),
            VinylColors.ChampagneGold.copy(alpha = 0.38f),
            VinylColors.ChampagneGold
        )
        AudioQualityTier.STANDARD_LOSSY, AudioQualityTier.UNKNOWN -> Triple(
            VinylColors.SurfaceHighlight,
            VinylColors.HairlineBorder,
            VinylColors.MutedSlateText
        )
    }

    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(0.75.dp, border)
    ) {
        Text(
            text = quality.badgeText,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun CoverArtwork(
    artworkUri: String?,
    contentDescription: String?,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1A2133), Color(0xFF0E121C))
                )
            )
            .border(0.75.dp, VinylColors.GlassBorderBrush, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Album,
            contentDescription = null,
            tint = VinylColors.AmberGold.copy(alpha = 0.48f),
            modifier = Modifier.size(size * 0.44f)
        )
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Luxury 2-column Vinyl Album Sleeve Card featuring a matte vinyl disc peeking
 * out from the right edge of the square cover sleeve.
 */
@Composable
fun VinylAlbumSleeveCard(
    album: AlbumGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = VinylColors.GlassCard,
        border = BorderStroke(0.8.dp, VinylColors.GlassBorderBrush)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.14f),
                contentAlignment = Alignment.CenterStart
            ) {
                // Peeking matte vinyl record on the right
                Canvas(
                    modifier = Modifier
                        .fillMaxSize(0.86f)
                        .aspectRatio(1f)
                        .align(Alignment.CenterEnd)
                ) {
                    val r = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(color = Color(0xFF0B0D13), radius = r, center = center)
                    drawCircle(
                        color = VinylColors.AmberGold.copy(alpha = 0.25f),
                        radius = r - 1f,
                        center = center,
                        style = Stroke(1.4f)
                    )
                    for (g in 1..4) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = r * (0.50f + g * 0.11f),
                            center = center,
                            style = Stroke(1f)
                        )
                    }
                    drawCircle(color = VinylColors.AmberGold.copy(alpha = 0.85f), radius = r * 0.28f, center = center)
                    drawCircle(color = VinylColors.ObsidianBg, radius = r * 0.08f, center = center)
                }

                // Front square cover sleeve with soft shadow
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .aspectRatio(1f)
                        .shadow(10.dp, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(VinylColors.ElevatedCard)
                        .border(0.8.dp, VinylColors.GlassBorderBrush, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = null,
                        tint = VinylColors.AmberGold.copy(alpha = 0.4f),
                        modifier = Modifier.size(44.dp)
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
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = VinylColors.MistText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.labelMedium,
                    color = VinylColors.MutedSlateText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${album.tracks.size}首",
                    style = MaterialTheme.typography.labelSmall,
                    color = VinylColors.AmberGold
                )
            }
        }
    }
}

@Composable
fun ArtistCircleCard(
    artist: ArtistGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(VinylColors.ElevatedCard)
                .border(1.2.dp, VinylColors.AmberGold.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = VinylColors.AmberGold.copy(alpha = 0.55f),
                modifier = Modifier.size(34.dp)
            )
            if (!artist.artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = artist.artworkUri,
                    contentDescription = artist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = VinylColors.MistText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${artist.tracks.size} 首",
            style = MaterialTheme.typography.labelSmall,
            color = VinylColors.DimText
        )
    }
}

@Composable
fun TrackRowItem(
    track: Track,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isCachedOffline: Boolean = false,
    onClick: () -> Unit,
    onEnqueueNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onCacheOffline: (() -> Unit)? = null,
    extraMenuActionLabel: String? = null,
    onExtraMenuAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val rowBg = if (isCurrentTrack) {
        VinylColors.AmberGold.copy(alpha = 0.11f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            CoverArtwork(
                artworkUri = track.artworkUri,
                contentDescription = track.title,
                size = 50.dp,
                cornerRadius = 11.dp
            )
            if (isCurrentTrack) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(11.dp))
                        .background(VinylColors.ObsidianBg.copy(alpha = 0.50f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = VinylColors.AmberGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (isCurrentTrack) VinylColors.ChampagneGold else VinylColors.MistText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                QualityBadgePill(quality = track.qualityInfo)
                if (isCachedOffline) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = "已离线缓存",
                        tint = VinylColors.LosslessEmerald,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = "${track.artist} · ${track.sourceLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VinylColors.MutedSlateText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        if (track.durationMs > 0L) {
            Text(
                text = Track.formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = VinylColors.DimText,
                maxLines = 1
            )
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "收藏",
                tint = if (isFavorite) VinylColors.AmberGold else VinylColors.DimText,
                modifier = Modifier.size(19.dp)
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "更多操作",
                    tint = VinylColors.MutedSlateText,
                    modifier = Modifier.size(20.dp)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = VinylColors.ElevatedCard
            ) {
                DropdownMenuItem(
                    text = { Text("下一首播放", color = VinylColors.MistText) },
                    leadingIcon = {
                        Icon(Icons.Rounded.QueuePlayNext, contentDescription = null, tint = VinylColors.AmberGold)
                    },
                    onClick = {
                        menuExpanded = false
                        onEnqueueNext()
                    }
                )
                DropdownMenuItem(
                    text = { Text("加入歌单", color = VinylColors.MistText) },
                    leadingIcon = {
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, tint = VinylColors.MutedSlateText)
                    },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    }
                )
                if (track.isRemoteStream && onCacheOffline != null) {
                    DropdownMenuItem(
                        text = { Text(if (isCachedOffline) "重新离线缓存" else "离线缓存此曲", color = VinylColors.MistText) },
                        leadingIcon = {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = VinylColors.LosslessEmerald)
                        },
                        onClick = {
                            menuExpanded = false
                            onCacheOffline()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(if (isFavorite) "取消收藏" else "加入收藏", color = VinylColors.MistText) },
                    leadingIcon = {
                        Icon(
                            if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = VinylColors.AmberGold
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onToggleFavorite()
                    }
                )
                if (extraMenuActionLabel != null && onExtraMenuAction != null) {
                    DropdownMenuItem(
                        text = { Text(extraMenuActionLabel, color = VinylColors.ErrorCrimson) },
                        onClick = {
                            menuExpanded = false
                            onExtraMenuAction()
                        }
                    )
                }
            }
        }
    }
}

/**
 * Floating Smoked-Glass Mini-Player supporting:
 * - Horizontal swipe left/right to skip Next / Previous track (with haptic feedback)
 * - Vertical swipe up or tap to expand full-screen Now Playing
 * - Spinning miniature vinyl cover + dynamic cover-derived luminous border
 */
@Composable
fun GlassMiniPlayerBar(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val ambient = rememberCoverAmbientColor(track.artworkUri)
    val animatedBorder by animateColorAsState(
        targetValue = ambient.copy(alpha = 0.55f),
        animationSpec = tween(550),
        label = "miniBorder"
    )
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    var miniSpin by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    miniSpin = (miniSpin + ((ns - lastNs) / 1_000_000_000f) * 32f) % 360f
                }
                lastNs = ns
            }
        }
    }

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .pointerInput(track.stableKey) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onDragEnd = {
                        if (dragX < -75f) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSkipNext()
                        } else if (dragX > 75f) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSkipPrevious()
                        }
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                    onHorizontalDrag = { _, delta -> dragX += delta }
                )
            }
            .pointerInput(track.stableKey) {
                detectVerticalDragGestures(
                    onDragStart = { dragY = 0f },
                    onDragEnd = {
                        if (dragY < -55f) {
                            onExpand()
                        }
                        dragY = 0f
                    },
                    onDragCancel = { dragY = 0f },
                    onVerticalDrag = { _, delta -> dragY += delta }
                )
            }
            .clickable(onClick = onExpand),
        shape = RoundedCornerShape(18.dp),
        color = VinylColors.GlassCard,
        border = BorderStroke(1.dp, animatedBorder),
        shadowElevation = 12.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.4.dp),
                color = VinylColors.AmberGold,
                trackColor = VinylColors.HairlineBorder.copy(alpha = 0.5f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(animatedBorder.copy(alpha = 0.16f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Spinning mini vinyl cover
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .rotate(miniSpin)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0D13))
                        .border(1.5.dp, VinylColors.AmberGold.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!track.artworkUri.isNullOrBlank()) {
                        AsyncImage(
                            model = track.artworkUri,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize(0.76f)
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = VinylColors.AmberGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(VinylColors.ObsidianBg)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        color = VinylColors.MistText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${track.artist} · ${track.qualityInfo.badgeText}",
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.MutedSlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            strokeWidth = 2.dp,
                            color = VinylColors.AmberGold
                        )
                    }
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlayPause()
                    }) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                            tint = VinylColors.ChampagneGold,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipNext()
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "下一首",
                        tint = VinylColors.MistText,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

/**
 * Photorealistic luxury dark Hi-Fi vinyl turntable with beveled metallic platter rim,
 * micro-grooves, specular light sheen, circular cover label, brass spindle, and
 * damped pivoting S-shaped tonearm with glowing stylus indicator.
 */
@Composable
fun LuxuryVinylTurntable(
    artworkUri: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    var rotationDegrees by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val deltaSec = (frameNs - lastFrameNs) / 1_000_000_000f
                    rotationDegrees = (rotationDegrees + deltaSec * 20f) % 360f
                }
                lastFrameNs = frameNs
            }
        }
    }

    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 21f else 0f,
        animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
        label = "luxuryTonearm"
    )

    Box(
        modifier = modifier
            .fillMaxWidth(0.82f)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        // Outer plinth ambient shadow ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        VinylColors.AmberGold.copy(alpha = if (isPlaying) 0.16f else 0.06f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = r
                ),
                radius = r,
                center = center
            )
            // Brushed aluminum platter bezel
            drawCircle(
                color = Color(0xFF1A202D),
                radius = r * 0.93f,
                center = center,
                style = Stroke(width = 4.dp.toPx())
            )
            drawCircle(
                color = VinylColors.ChampagneGold.copy(alpha = 0.28f),
                radius = r * 0.93f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Rotating vinyl record
        Box(
            modifier = Modifier
                .fillMaxSize(0.89f)
                .rotate(rotationDegrees),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1E2433), Color(0xFF0C0F16), Color(0xFF05070B)),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )

                // Micro-grooves with realistic lead-in & band breaks
                val grooveCount = 18
                for (i in 1..grooveCount) {
                    val frac = 0.44f + 0.51f * (i.toFloat() / grooveCount)
                    val isTrackGap = (i == 6 || i == 12)
                    drawCircle(
                        color = Color.White.copy(alpha = if (isTrackGap) 0.11f else 0.036f),
                        radius = r * frac,
                        center = center,
                        style = Stroke(width = if (isTrackGap) 1.5f else 0.9f)
                    )
                }

                // Twin diagonal vinyl specular light cones
                drawArc(
                    color = VinylColors.ChampagneGold.copy(alpha = 0.11f),
                    startAngle = -52f,
                    sweepAngle = 36f,
                    useCenter = false,
                    style = Stroke(width = r * 0.26f)
                )
                drawArc(
                    color = VinylColors.ChampagneGold.copy(alpha = 0.08f),
                    startAngle = 128f,
                    sweepAngle = 36f,
                    useCenter = false,
                    style = Stroke(width = r * 0.26f)
                )
            }

            // High-res circular vinyl label
            Box(
                modifier = Modifier
                    .fillMaxSize(0.45f)
                    .clip(CircleShape)
                    .border(2.2.dp, VinylColors.AmberGold.copy(alpha = 0.78f), CircleShape)
                    .background(VinylColors.ElevatedCard),
                contentAlignment = Alignment.Center
            ) {
                if (!artworkUri.isNullOrBlank()) {
                    AsyncImage(
                        model = artworkUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = null,
                        tint = VinylColors.AmberGold,
                        modifier = Modifier.size(38.dp)
                    )
                }
                // Center brass spindle
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(VinylColors.ObsidianBg)
                        .border(2.2.dp, VinylColors.ChampagneGold, CircleShape)
                )
            }
        }

        // Articulated luxury brass tonearm overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.90f, size.height * 0.13f)
            val rad = Math.toRadians((104f + tonearmAngle).toDouble())
            val armLen = size.minDimension * 0.44f
            val elbow = Offset(
                pivot.x + (cos(rad) * armLen).toFloat(),
                pivot.y + (sin(rad) * armLen).toFloat()
            )
            val headRad = Math.toRadians((126f + tonearmAngle).toDouble())
            val tip = Offset(
                elbow.x + (cos(headRad) * (size.minDimension * 0.12f)).toFloat(),
                elbow.y + (sin(headRad) * (size.minDimension * 0.12f)).toFloat()
            )
            // Counterweight behind pivot
            val backRad = rad + Math.PI
            val counterEnd = Offset(
                pivot.x + (cos(backRad) * (size.minDimension * 0.08f)).toFloat(),
                pivot.y + (sin(backRad) * (size.minDimension * 0.08f)).toFloat()
            )

            // Counterweight rod & cylinder
            drawLine(
                color = Color(0xFF8B93A6),
                start = pivot,
                end = counterEnd,
                strokeWidth = 8.dp.toPx(),
                cap = StrokeCap.Butt
            )
            // Gimbal housing
            drawCircle(color = Color(0xFF1D2331), radius = 15.dp.toPx(), center = pivot)
            drawCircle(
                color = VinylColors.ChampagneGold.copy(alpha = 0.78f),
                radius = 15.dp.toPx(),
                center = pivot,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(color = VinylColors.AmberGold, radius = 5.dp.toPx(), center = pivot)

            // Metallic tonearm tube
            drawLine(
                color = VinylColors.ChampagneGold.copy(alpha = 0.92f),
                start = pivot,
                end = elbow,
                strokeWidth = 3.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Headshell cartridge
            drawLine(
                color = VinylColors.AmberGold,
                start = elbow,
                end = tip,
                strokeWidth = 7.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Glowing stylus LED when playing
            if (isPlaying) {
                drawCircle(
                    color = VinylColors.ChampagneGold,
                    radius = 3.2.dp.toPx(),
                    center = tip
                )
            }
        }
    }
}

@Composable
fun rememberCoverAmbientColor(artworkUri: String?): Color {
    val context = LocalContext.current
    var ambientColor by remember(artworkUri) { mutableStateOf(Color(0xFF231A0F)) }

    LaunchedEffect(artworkUri) {
        if (artworkUri.isNullOrBlank()) {
            ambientColor = Color(0xFF231A0F)
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(context)
                val req = ImageRequest.Builder(context)
                    .data(artworkUri)
                    .allowHardware(false)
                    .size(128)
                    .build()
                val res = loader.execute(req)
                if (res is SuccessResult) {
                    val bitmap = res.image.toBitmap()
                    val palette = Palette.from(bitmap).generate()
                    val swatchRgb = palette.vibrantSwatch?.rgb
                        ?: palette.darkVibrantSwatch?.rgb
                        ?: palette.mutedSwatch?.rgb
                        ?: palette.darkMutedSwatch?.rgb
                    swatchRgb?.let { Color(it) }
                } else {
                    null
                }
            }.getOrNull()
        }
        if (extracted != null) {
            ambientColor = extracted
        }
    }
    return ambientColor
}
