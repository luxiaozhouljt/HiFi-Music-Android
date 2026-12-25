package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.luxiaozhouljt.hifimusic.ui.components.HeadphoneStar
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors

/** Artwork rotates independently of the stationary reflections and minute marks. */
@Composable
internal fun RecordPlayer(artworkUri: String?, playing: Boolean, diameter: Dp) {
    val angle = remember(artworkUri) { Animatable(0f) }
    LaunchedEffect(angle, playing) {
        if (playing) {
            angle.animateTo(
                angle.value + 360f,
                animationSpec = infiniteRepeatable(tween(30_000, easing = LinearEasing))
            )
        }
    }
    Box(
        modifier = Modifier.size(diameter).drawWithCache {
            val r = size.minDimension / 2
            val halo = Brush.radialGradient(listOf(Color(0x709747D5), Color.Transparent), radius = r)
            val rim = Brush.sweepGradient(
                0f to VinylColors.Rose, 0.28f to VinylColors.Purple,
                0.48f to VinylColors.Accent, 0.73f to Color(0xFFFFDC9B),
                0.87f to VinylColors.Orange, 1f to VinylColors.Rose
            )
            val disc = Brush.sweepGradient(
                listOf(Color(0xFF19171F), Color(0xFF58505C), Color(0xFF0B0A10),
                    Color(0xFF302B35), Color(0xFF110F18), Color(0xFF514755),
                    Color(0xFF15131A), Color(0xFF282530), Color(0xFF19171F))
            )
            val groove = Stroke((0.45.dp.toPx()).coerceAtLeast(0.8f))
            val ring = Stroke(r * 0.022f, cap = StrokeCap.Round)
            val tick = 1.25.dp.toPx()
            onDrawBehind {
                drawCircle(halo, r)
                repeat(96) { i ->
                    val major = i % 8 == 0
                    rotate(i * 3.75f) {
                        drawLine(
                            if (major) VinylColors.Ink else Color(0x66FFFFFF),
                            Offset(r, r * (if (major) 0.018f else 0.04f)),
                            Offset(r, r * 0.083f), tick, StrokeCap.Round
                        )
                    }
                }
                drawCircle(rim, r * 0.877f)
                drawCircle(disc, r * 0.848f)
                repeat(12) { i ->
                    drawCircle(Color(0x2AFFFFFF), r * (0.668f + i * 0.015f), style = groove)
                }
                drawCircle(VinylColors.Background, r * 0.658f)
                drawCircle(rim, r * 0.646f, style = ring)
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.fillMaxSize(0.635f).graphicsLayer { rotationZ = angle.value }
                .clip(CircleShape).background(Brush.linearGradient(listOf(VinylColors.Purple, VinylColors.Rose))),
            contentAlignment = Alignment.Center
        ) {
            if (!artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUri, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                )
            } else {
                HeadphoneStar(Modifier.fillMaxSize(0.68f))
            }
        }
        if (!artworkUri.isNullOrBlank()) {
            Box(Modifier.fillMaxSize(0.925f)) {
                HeadphoneStar(Modifier.align(Alignment.BottomEnd).size(diameter * 0.235f).rotate(14f))
            }
        }
    }
}
