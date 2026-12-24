package com.luxiaozhouljt.hifimusic.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Midnight Echo atmospheric radial backdrop combining deep midnight navy, subtle violet-blue bloom,
 * and gentle cover art tinting.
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
        label = "midnightAmbient"
    )

    Box(modifier = modifier.background(VinylColors.ObsidianBg)) {
        if (!artworkUri.isNullOrBlank()) {
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier
                    .fillMaxSize()
                    .blur(84.dp)
                    .alpha(0.24f)
            } else {
                Modifier
                    .fillMaxSize()
                    .alpha(0.10f)
            }
            AsyncImage(
                model = artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = blurModifier
            )
        }

        // Signature Midnight Echo top-center violet-indigo celestial bloom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            VinylColors.AmberGold.copy(alpha = 0.22f),
                            animatedAmbient.copy(alpha = 0.18f),
                            VinylColors.ObsidianBg.copy(alpha = 0.96f)
                        ),
                        center = Offset(540f, 440f),
                        radius = 1100f
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to VinylColors.ObsidianBg.copy(alpha = 0.42f),
                            0.42f to Color.Transparent,
                            0.82f to VinylColors.ObsidianBg.copy(alpha = 0.95f),
                            1.0f to VinylColors.ObsidianBg
                        )
                    )
                )
        )
    }
}

/**
 * Signature Midnight Echo Circular Luminous Orbital Progress Disc:
 * Rotating circular cover inside a deep glass bezel surrounded by a violet -> cyan glowing arc
 * and a starlight luminous dot at the progress tip.
 */
@Composable
fun MidnightOrbitalDisc(
    artworkUri: String?,
    progress: Float,
    isPlaying: Boolean,
    discSize: Dp = 276.dp,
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
                    rotationDegrees = (rotationDegrees + deltaSec * 12f) % 360f
                }
                lastFrameNs = frameNs
            }
        }
    }

    val discScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.95f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "orbitalScale"
    )

    val clampedProgress = progress.coerceIn(0f, 1f)
    val coverSize = discSize * 0.717f

    Box(
        modifier = modifier
            .size(discSize)
            .scale(discScale),
        contentAlignment = Alignment.Center
    ) {
        // Outer luminous orbital ring + 72 celestial micro-dots + progress arc + starlight tip
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f - 20.dp.toPx()

            // Soft celestial ambient halo behind the disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        VinylColors.AmberGold.copy(alpha = if (isPlaying) 0.28f else 0.14f),
                        VinylColors.CyanSpark.copy(alpha = if (isPlaying) 0.10f else 0.04f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension / 2f
                ),
                radius = size.minDimension / 2f,
                center = center
            )

            // 72 delicate outer micro-dots encircling the dial (exact Midnight Echo detail)
            val dotRingR = outerR + 11.dp.toPx()
            val dotCount = 72
            for (d in 0 until dotCount) {
                val angleRad = (-90.0 + d * (360.0 / dotCount)) * (PI / 180.0)
                val dotPos = Offset(
                    center.x + (cos(angleRad) * dotRingR).toFloat(),
                    center.y + (sin(angleRad) * dotRingR).toFloat()
                )
                val isLit = (d.toFloat() / dotCount) <= clampedProgress
                drawCircle(
                    color = if (isLit) Color(0xFF7C88B8).copy(alpha = 0.55f) else Color(0xFF394162).copy(alpha = 0.34f),
                    radius = if (d % 6 == 0) 1.3.dp.toPx() else 0.9.dp.toPx(),
                    center = dotPos
                )
            }

            // Deep recessed dark bezel groove around circular artwork
            drawCircle(
                color = Color(0xFF0C0F1B),
                radius = outerR - 4.dp.toPx(),
                center = center
            )

            // Base inactive track ring
            drawCircle(
                color = Color(0xFF20263D).copy(alpha = 0.85f),
                radius = outerR,
                center = center,
                style = Stroke(width = 2.4.dp.toPx())
            )

            // Inner subtle glass bezel ring
            drawCircle(
                color = Color.White.copy(alpha = 0.07f),
                radius = outerR - 11.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            val startAngle = -90f
            val sweepAngle = (clampedProgress * 360f).coerceAtLeast(3f)
            val arcTopLeft = Offset(center.x - outerR, center.y - outerR)
            val arcSize = Size(outerR * 2f, outerR * 2f)

            // Outer soft glow behind progress arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        VinylColors.CyanSpark.copy(alpha = 0.36f),
                        VinylColors.VioletBright.copy(alpha = 0.46f),
                        VinylColors.IndigoDeep.copy(alpha = 0.38f),
                        VinylColors.CyanSpark.copy(alpha = 0.36f)
                    ),
                    center = center
                ),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
            )

            // Crisp luminous progress arc (electric violet -> indigo -> sky cyan)
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        VinylColors.CyanSpark,
                        VinylColors.VioletBright,
                        VinylColors.IndigoDeep,
                        VinylColors.CyanSpark
                    ),
                    center = center
                ),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
            )

            // Luminous starlight orb at progress tip
            val tipRad = (startAngle + sweepAngle) * (PI / 180.0)
            val tipPos = Offset(
                center.x + (cos(tipRad) * outerR).toFloat(),
                center.y + (sin(tipRad) * outerR).toFloat()
            )
            drawCircle(
                color = VinylColors.CyanSpark.copy(alpha = 0.45f),
                radius = 9.dp.toPx(),
                center = tipPos
            )
            drawCircle(
                color = Color(0xFFE0F2FE),
                radius = 3.6.dp.toPx(),
                center = tipPos
            )
        }

        // Circular rotating album artwork centered inside the recessed bezel
        Box(
            modifier = Modifier
                .size(coverSize)
                .shadow(24.dp, CircleShape)
                .clip(CircleShape)
                .border(1.2.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF1F2747), Color(0xFF0E1224))
                    )
                )
                .rotate(rotationDegrees),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Album,
                contentDescription = null,
                tint = VinylColors.ChampagneGold.copy(alpha = 0.45f),
                modifier = Modifier.size(64.dp)
            )
            if (!artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun QualityBadgePill(
    quality: AudioQualityInfo,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (quality.tier) {
        AudioQualityTier.HI_RES -> VinylColors.AmberGold.copy(alpha = 0.22f) to VinylColors.ChampagneGold
        AudioQualityTier.LOSSLESS_FLAC, AudioQualityTier.LOSSLESS_WAV -> VinylColors.CyanSpark.copy(alpha = 0.16f) to VinylColors.CyanSpark
        AudioQualityTier.HQ_320 -> VinylColors.ChampagneGold.copy(alpha = 0.14f) to VinylColors.ChampagneGold
        AudioQualityTier.STANDARD_LOSSY, AudioQualityTier.UNKNOWN -> Color.White.copy(alpha = 0.08f) to VinylColors.MutedSlateText
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .padding(horizontal = 5.5.dp, vertical = 1.5.dp)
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
                    listOf(Color(0xFF1D2340), Color(0xFF101426))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Album,
            contentDescription = null,
            tint = VinylColors.ChampagneGold.copy(alpha = 0.35f),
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
 * Clean Midnight Echo album card with crisp rounded cover artwork and refined typography.
 */
@Composable
fun VinylAlbumSleeveCard(
    album: AlbumGroup,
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
                .shadow(14.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .border(0.8.dp, VinylColors.HairlineBorder, RoundedCornerShape(16.dp))
                .background(VinylColors.ElevatedCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Album,
                contentDescription = null,
                tint = VinylColors.ChampagneGold.copy(alpha = 0.35f),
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

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = VinylColors.MistText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = album.artist,
            style = MaterialTheme.typography.labelMedium,
            color = VinylColors.MutedSlateText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(82.dp)
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .border(1.dp, VinylColors.HairlineBorder, CircleShape)
                .background(VinylColors.ElevatedCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = VinylColors.ChampagneGold.copy(alpha = 0.45f),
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
        Spacer(modifier = Modifier.height(8.dp))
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isCurrentTrack) VinylColors.AmberGold.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            CoverArtwork(
                artworkUri = track.artworkUri,
                contentDescription = track.title,
                size = 48.dp,
                cornerRadius = 11.dp
            )
            if (isCurrentTrack) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(11.dp))
                        .background(VinylColors.ObsidianBg.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = VinylColors.ChampagneGold,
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

        Spacer(modifier = Modifier.width(6.dp))

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "收藏",
                tint = if (isFavorite) VinylColors.VioletBright else VinylColors.DimText,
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
                    tint = VinylColors.DimText,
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
                        Icon(Icons.Rounded.QueuePlayNext, contentDescription = null, tint = VinylColors.ChampagneGold)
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
                            tint = VinylColors.VioletBright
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
 * Midnight Echo floating glass mini-player with violet-cyan progress line and gesture skip/expand.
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

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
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
            .clickable(onClick = onExpand),
        shape = RoundedCornerShape(18.dp),
        color = VinylColors.GlassCard,
        border = BorderStroke(0.8.dp, VinylColors.GlassBorderBrush),
        shadowElevation = 16.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                VinylColors.AmberGold.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .border(1.dp, VinylColors.ChampagneGold.copy(alpha = 0.35f), CircleShape)
                ) {
                    CoverArtwork(
                        artworkUri = track.artworkUri,
                        contentDescription = track.title,
                        size = 42.dp,
                        cornerRadius = 21.dp
                    )
                }

                Spacer(modifier = Modifier.width(11.dp))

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

                Box(
                    modifier = Modifier.size(38.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 2.dp,
                            color = VinylColors.CyanSpark
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(VinylColors.PlayOrbGradient)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTogglePlayPause()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipNext()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "下一首",
                        tint = VinylColors.MutedSlateText,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Sleek luminous violet -> cyan gradient progress line
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            ) {
                drawRect(color = Color.White.copy(alpha = 0.06f))
                if (progress > 0f) {
                    drawRect(
                        brush = VinylColors.AccentGradient,
                        size = Size(size.width * progress, size.height)
                    )
                }
            }
        }
    }
}

@Composable
fun rememberCoverAmbientColor(artworkUri: String?): Color {
    val context = LocalContext.current
    var ambientColor by remember(artworkUri) { mutableStateOf(Color(0xFF1F1B4D)) }

    LaunchedEffect(artworkUri) {
        if (artworkUri.isNullOrBlank()) {
            ambientColor = Color(0xFF1F1B4D)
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
