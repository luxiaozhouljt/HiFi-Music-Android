package com.luxiaozhouljt.hifimusic.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.luxiaozhouljt.hifimusic.core.model.AudioQualityInfo
import com.luxiaozhouljt.hifimusic.core.model.AudioQualityTier
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun QualityBadgePill(
    quality: AudioQualityInfo,
    modifier: Modifier = Modifier
) {
    val (bg, border, fg) = when (quality.tier) {
        AudioQualityTier.HI_RES -> Triple(
            VinylColors.AmberGold.copy(alpha = 0.16f),
            VinylColors.AmberGold.copy(alpha = 0.55f),
            VinylColors.ChampagneGold
        )
        AudioQualityTier.LOSSLESS_FLAC, AudioQualityTier.LOSSLESS_WAV -> Triple(
            VinylColors.LosslessEmerald.copy(alpha = 0.14f),
            VinylColors.LosslessEmerald.copy(alpha = 0.45f),
            VinylColors.LosslessEmerald
        )
        AudioQualityTier.HQ_320 -> Triple(
            VinylColors.ChampagneGold.copy(alpha = 0.10f),
            VinylColors.ChampagneGold.copy(alpha = 0.35f),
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
    cornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(VinylColors.ElevatedCard)
            .border(0.75.dp, VinylColors.HairlineBorder, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Album,
            contentDescription = null,
            tint = VinylColors.AmberGold.copy(alpha = 0.45f),
            modifier = Modifier.size(size * 0.46f)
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

@Composable
fun TrackRowItem(
    track: Track,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onEnqueueNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    extraMenuActionLabel: String? = null,
    onExtraMenuAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val rowBg = if (isCurrentTrack) {
        VinylColors.AmberGold.copy(alpha = 0.09f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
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
                        .background(VinylColors.ObsidianBg.copy(alpha = 0.45f)),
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
                color = if (isCurrentTrack) VinylColors.AmberGold else VinylColors.MistText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QualityBadgePill(quality = track.qualityInfo)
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
            modifier = Modifier.size(36.dp)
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
                modifier = Modifier.size(36.dp)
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

@Composable
fun MiniPlayerBar(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clickable(onClick = onExpand),
        shape = RoundedCornerShape(16.dp),
        color = VinylColors.SlateCard,
        border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.2.dp),
                color = VinylColors.AmberGold,
                trackColor = VinylColors.HairlineBorder
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArtwork(
                    artworkUri = track.artworkUri,
                    contentDescription = track.title,
                    size = 42.dp,
                    cornerRadius = 10.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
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
                Spacer(modifier = Modifier.width(6.dp))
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
                    IconButton(onClick = onTogglePlayPause) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                            tint = VinylColors.AmberGold,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onSkipNext,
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

@Composable
fun VinylDiscVisualizer(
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
                    rotationDegrees = (rotationDegrees + deltaSec * 22f) % 360f
                }
                lastFrameNs = frameNs
            }
        }
    }

    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 18f else 0f,
        animationSpec = tween(durationMillis = 480, easing = LinearEasing),
        label = "tonearmAngle"
    )

    Box(
        modifier = modifier
            .fillMaxWidth(0.76f)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        // Rotating vinyl platter
        Box(
            modifier = Modifier
                .fillMaxSize(0.92f)
                .rotate(rotationDegrees),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Outer shadow & metallic rim
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1F2534), Color(0xFF0E1118), Color(0xFF06080C)),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )
                drawCircle(
                    color = VinylColors.AmberGold.copy(alpha = 0.25f),
                    radius = r - 1.5f,
                    center = center,
                    style = Stroke(width = 2f)
                )

                // Concentric matte grooves
                val grooveSteps = 12
                for (i in 1..grooveSteps) {
                    val gr = r * (0.44f + 0.50f * (i.toFloat() / grooveSteps))
                    drawCircle(
                        color = Color.White.copy(alpha = if (i % 3 == 0) 0.075f else 0.032f),
                        radius = gr,
                        center = center,
                        style = Stroke(width = 1.1f)
                    )
                }

                // Subtle specular sheen wedge
                drawArc(
                    color = VinylColors.ChampagneGold.copy(alpha = 0.08f),
                    startAngle = -55f,
                    sweepAngle = 42f,
                    useCenter = false,
                    style = Stroke(width = r * 0.24f)
                )
                drawArc(
                    color = VinylColors.ChampagneGold.copy(alpha = 0.06f),
                    startAngle = 125f,
                    sweepAngle = 42f,
                    useCenter = false,
                    style = Stroke(width = r * 0.24f)
                )
            }

            // Center album art inside vinyl label
            Box(
                modifier = Modifier
                    .fillMaxSize(0.46f)
                    .clip(CircleShape)
                    .border(2.dp, VinylColors.AmberGold.copy(alpha = 0.65f), CircleShape)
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
                        modifier = Modifier.size(36.dp)
                    )
                }
                // Brass spindle
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(VinylColors.ObsidianBg)
                        .border(2.dp, VinylColors.ChampagneGold.copy(alpha = 0.85f), CircleShape)
                )
            }
        }

        // Minimalist golden tonearm overlay anchored at top-right
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.90f, size.height * 0.12f)
            val rad = Math.toRadians((106f + tonearmAngle).toDouble())
            val armLen = size.minDimension * 0.44f
            val elbow = Offset(
                pivot.x + (cos(rad) * armLen).toFloat(),
                pivot.y + (sin(rad) * armLen).toFloat()
            )
            val headRad = Math.toRadians((126f + tonearmAngle).toDouble())
            val tip = Offset(
                elbow.x + (cos(headRad) * (size.minDimension * 0.11f)).toFloat(),
                elbow.y + (sin(headRad) * (size.minDimension * 0.11f)).toFloat()
            )

            drawCircle(color = VinylColors.ElevatedCard, radius = 14f, center = pivot)
            drawCircle(
                color = VinylColors.AmberGold.copy(alpha = 0.8f),
                radius = 14f,
                center = pivot,
                style = Stroke(width = 2.5f)
            )
            drawLine(
                color = VinylColors.ChampagneGold.copy(alpha = 0.88f),
                start = pivot,
                end = elbow,
                strokeWidth = 5f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = VinylColors.AmberGold,
                start = elbow,
                end = tip,
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun rememberCoverAmbientColor(artworkUri: String?): Color {
    val context = LocalContext.current
    var ambientColor by remember(artworkUri) { mutableStateOf(Color(0xFF1D1710)) }

    LaunchedEffect(artworkUri) {
        if (artworkUri.isNullOrBlank()) {
            ambientColor = Color(0xFF1D1710)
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
                        ?: palette.darkMutedSwatch?.rgb
                        ?: palette.mutedSwatch?.rgb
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
