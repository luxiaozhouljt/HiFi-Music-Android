package com.luxiaozhouljt.hifimusic.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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

/**
 * Signature KIP top-right subtle olive-lime atmospheric radiance fading cleanly into pure carbon black.
 */
@Composable
fun KipAmbientBackdrop(
    modifier: Modifier = Modifier,
    glowStrength: Float = 0.42f
) {
    Box(
        modifier = modifier
            .background(VinylColors.ObsidianBg)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        VinylColors.KipOliveGlow.copy(alpha = glowStrength),
                        VinylColors.KipOliveGlow.copy(alpha = glowStrength * 0.25f),
                        Color.Transparent
                    ),
                    center = Offset(780f, 120f),
                    radius = 920f
                )
            )
    )
}

/**
 * Full-screen atmospheric backdrop for Now Playing & Album Detail:
 * Subtle cover color bleed blended with KIP carbon black and olive-lime radiance.
 */
@Composable
fun FluidCoverBackdrop(
    artworkUri: String?,
    ambientColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedAmbient by animateColorAsState(
        targetValue = ambientColor,
        animationSpec = tween(durationMillis = 700),
        label = "kipAmbient"
    )

    Box(modifier = modifier.background(VinylColors.ObsidianBg)) {
        if (!artworkUri.isNullOrBlank()) {
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier
                    .fillMaxSize()
                    .blur(88.dp)
                    .alpha(0.18f)
            } else {
                Modifier
                    .fillMaxSize()
                    .alpha(0.08f)
            }
            AsyncImage(
                model = artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = blurModifier
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            VinylColors.KipOliveGlow.copy(alpha = 0.34f),
                            animatedAmbient.copy(alpha = 0.14f),
                            VinylColors.ObsidianBg.copy(alpha = 0.96f)
                        ),
                        center = Offset(720f, 180f),
                        radius = 1050f
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to VinylColors.ObsidianBg.copy(alpha = 0.30f),
                            0.45f to Color.Transparent,
                            0.80f to VinylColors.ObsidianBg.copy(alpha = 0.96f),
                            1.0f to VinylColors.ObsidianBg
                        )
                    )
                )
        )
    }
}

/**
 * KIP signature circular outlined header icon button (dark glass or on-acid-lime dark outline).
 */
@Composable
fun KipCircularIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    onLightSurface: Boolean = false,
    highlighted: Boolean = false,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        onLightSurface -> VinylColors.OnAcidLime.copy(alpha = 0.35f)
        highlighted -> VinylColors.AcidLime
        else -> Color.White.copy(alpha = 0.22f)
    }
    val bgColor = when {
        onLightSurface -> Color.Transparent
        highlighted -> VinylColors.AmberContainer
        else -> Color.White.copy(alpha = 0.04f)
    }
    val tint = when {
        onLightSurface -> VinylColors.OnAcidLime
        highlighted -> VinylColors.AcidLime
        else -> VinylColors.MistText
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun QualityBadgePill(
    quality: AudioQualityInfo,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (quality.tier) {
        AudioQualityTier.HI_RES -> VinylColors.AmberContainer to VinylColors.AcidLime
        AudioQualityTier.LOSSLESS_FLAC, AudioQualityTier.LOSSLESS_WAV -> Color(0x1E4ADE80) to VinylColors.LosslessEmerald
        AudioQualityTier.HQ_320 -> Color(0x1AFFFFFF) to VinylColors.MistText
        AudioQualityTier.STANDARD_LOSSY, AudioQualityTier.UNKNOWN -> Color(0x12FFFFFF) to VinylColors.MutedSlateText
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = quality.badgeText,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = fg,
            maxLines = 1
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
                    listOf(Color(0xFF202429), Color(0xFF131518))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Album,
            contentDescription = null,
            tint = VinylColors.AcidLime.copy(alpha = 0.28f),
            modifier = Modifier.size(size * 0.42f)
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
 * Exact KIP Editorial Album/Set Card:
 * Rounded-square cover art with centered solid WHITE circular Play button,
 * subtle artist subtitle + title below.
 */
@Composable
fun VinylAlbumSleeveCard(
    album: AlbumGroup,
    onClick: () -> Unit,
    onQuickPlay: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .shadow(12.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .border(0.8.dp, VinylColors.HairlineBorder, RoundedCornerShape(16.dp))
                .background(VinylColors.ElevatedCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Album,
                contentDescription = null,
                tint = VinylColors.AcidLime.copy(alpha = 0.30f),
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
            // Signature KIP centered crisp WHITE circular Play button
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.94f))
                    .clickable(onClick = onQuickPlay ?: onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "播放专辑",
                    tint = VinylColors.ObsidianBg,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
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
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = VinylColors.MistText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Exact KIP Explore Artists portrait card: clean rounded-square cover + artist name + count.
 */
@Composable
fun ArtistCircleCard(
    artist: ArtistGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .border(0.8.dp, VinylColors.HairlineBorder, RoundedCornerShape(16.dp))
                .background(VinylColors.ElevatedCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = VinylColors.AcidLime.copy(alpha = 0.36f),
                modifier = Modifier.size(40.dp)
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
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = VinylColors.MistText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${artist.tracks.size} 首",
            style = MaterialTheme.typography.labelSmall,
            color = VinylColors.MutedSlateText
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

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (isCurrentTrack) VinylColors.AmberContainer else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                CoverArtwork(
                    artworkUri = track.artworkUri,
                    contentDescription = track.title,
                    size = 48.dp,
                    cornerRadius = 10.dp
                )
                if (isCurrentTrack) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(VinylColors.ObsidianBg.copy(alpha = 0.56f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = VinylColors.AcidLime,
                            modifier = Modifier.size(21.dp)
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
                    color = if (isCurrentTrack) VinylColors.AcidLime else VinylColors.MistText,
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
                            contentDescription = null,
                            tint = VinylColors.LosslessEmerald,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = "${track.artist} · ${track.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.MutedSlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "收藏",
                    tint = if (isFavorite) VinylColors.AcidLime else VinylColors.DimText,
                    modifier = Modifier.size(18.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "更多",
                        tint = VinylColors.MutedSlateText,
                        modifier = Modifier.size(19.dp)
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
                            Icon(Icons.Rounded.QueuePlayNext, contentDescription = null, tint = VinylColors.AcidLime)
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
                            text = { Text(if (isCachedOffline) "重新离线缓存" else "离线缓存", color = VinylColors.MistText) },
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
                        text = { Text(if (isFavorite) "取消收藏" else "收藏", color = VinylColors.MistText) },
                        leadingIcon = {
                            Icon(
                                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = VinylColors.AcidLime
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
        HorizontalDivider(
            color = VinylColors.SubtleDivider,
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 70.dp, end = 12.dp)
        )
    }
}

/**
 * Exact KIP Docked Mini-Player:
 * Full-width carbon dock with top hairline progress bar, crisp square artwork on left,
 * title/artist in middle, and Previous + Acid-Lime Halo Play/Pause + Next on right.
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
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(VinylColors.GlassCard)
            .pointerInput(track.stableKey) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onDragEnd = {
                        if (dragX < -70f) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSkipNext()
                        } else if (dragX > 70f) {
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
                        if (dragY < -50f) onExpand()
                        dragY = 0f
                    },
                    onDragCancel = { dragY = 0f },
                    onVerticalDrag = { _, delta -> dragY += delta }
                )
            }
            .clickable(onClick = onExpand)
    ) {
        // Ultra-crisp top hairline progress track (Acid Lime active line)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
        ) {
            drawRect(color = Color.White.copy(alpha = 0.08f))
            if (progress > 0f) {
                drawRect(
                    color = VinylColors.AcidLime,
                    size = Size(size.width * progress, size.height)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArtwork(
                artworkUri = track.artworkUri,
                contentDescription = track.title,
                size = 44.dp,
                cornerRadius = 9.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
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

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSkipPrevious()
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "上一首",
                    tint = VinylColors.MistText,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Signature KIP olive-lime glowing Play/Pause circle
            Box(
                modifier = Modifier.size(38.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(36.dp),
                        strokeWidth = 2.dp,
                        color = VinylColors.AcidLime
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(VinylColors.AmberContainer)
                        .border(1.dp, VinylColors.AcidLime.copy(alpha = 0.55f), CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTogglePlayPause()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "暂停" else "播放",
                        tint = VinylColors.AcidLime,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSkipNext()
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "下一首",
                    tint = VinylColors.MistText,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun rememberCoverAmbientColor(artworkUri: String?): Color {
    val context = LocalContext.current
    var ambientColor by remember(artworkUri) { mutableStateOf(VinylColors.KipOliveGlow) }

    LaunchedEffect(artworkUri) {
        if (artworkUri.isNullOrBlank()) {
            ambientColor = VinylColors.KipOliveGlow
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
                    val swatchRgb = palette.darkVibrantSwatch?.rgb
                        ?: palette.vibrantSwatch?.rgb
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
