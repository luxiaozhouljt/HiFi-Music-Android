package com.starchord.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.starchord.app.ui.components.HeadphoneStar
import com.starchord.app.ui.theme.VinylColors

/**
 * Hi-Fi turntable vinyl record player:
 * - Smoothly spinning artwork & subtle spindle center
 * - Animated metallic tonearm + stylus that pivots onto the vinyl grooves when playing
 *   and lifts back to rest outside the rim when paused
 * - Unclipped signature HeadphoneStar mascot badge in the bottom-right corner.
 */
@Composable
internal fun RecordPlayer(artworkUri: String?, playing: Boolean, diameter: Dp) {
    val angle = remember(artworkUri) { Animatable(0f) }
    LaunchedEffect(angle, playing) {
        if (playing) {
            angle.animateTo(
                angle.value + 360f,
                animationSpec = infiniteRepeatable(tween(28_000, easing = LinearEasing))
            )
        }
    }

    // Tonearm angle around top-right pivot:
    // -8° lands stylus squarely on the dark vinyl grooves (r ≈ 0.374W);
    // -24° parks stylus cleanly off the disc rim (r ≈ 0.473W) without touching the bottom-right star.
    val armRotation by animateFloatAsState(
        targetValue = if (playing) -8f else -24f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "tonearm"
    )

    Box(
        modifier = Modifier
            .size(diameter)
            .drawWithCache {
                val r = size.minDimension / 2f
                val halo = Brush.radialGradient(listOf(Color(0x6E9747D5), Color.Transparent), radius = r)
                val rim = Brush.sweepGradient(
                    0f to VinylColors.Rose, 0.28f to VinylColors.Purple,
                    0.48f to VinylColors.Accent, 0.73f to Color(0xFFFFDC9B),
                    0.87f to VinylColors.Orange, 1f to VinylColors.Rose
                )
                val disc = Brush.sweepGradient(
                    listOf(
                        Color(0xFF19171F), Color(0xFF58505C), Color(0xFF0B0A10),
                        Color(0xFF302B35), Color(0xFF110F18), Color(0xFF514755),
                        Color(0xFF15131A), Color(0xFF282530), Color(0xFF19171F)
                    )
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
                                Offset(r, r * 0.083f),
                                tick,
                                StrokeCap.Round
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
        // Spinning circular artwork center label + realistic center spindle pin
        Box(
            modifier = Modifier
                .fillMaxSize(0.635f)
                .graphicsLayer { rotationZ = angle.value }
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(VinylColors.Purple, VinylColors.Rose))),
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
                HeadphoneStar(Modifier.fillMaxSize(0.68f))
            }
            // Subtle center spindle ring for authentic turntable depth
            Canvas(Modifier.size(diameter * 0.075f)) {
                val sr = size.minDimension / 2f
                drawCircle(Color(0xCC121117), sr)
                drawCircle(Color(0xFFE7D6FF), sr * 0.56f, style = Stroke(sr * 0.18f))
                drawCircle(Color(0xFF0A090F), sr * 0.34f)
            }
        }

        // Complete, unclipped HeadphoneStar mascot badge at bottom-right
        if (!artworkUri.isNullOrBlank()) {
            HeadphoneStar(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = diameter * 0.015f, bottom = diameter * 0.015f)
                    .size(diameter * 0.225f)
                    .rotate(12f)
            )
        }

        // Animated Hi-Fi metallic tonearm + stylus mounted at top-right
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.minDimension
            val pivot = Offset(w * 0.875f, w * 0.115f)
            val shadowDelta = Offset(w * 0.008f, w * 0.014f)

            rotate(degrees = armRotation, pivot = pivot) {
                val tail = Offset(pivot.x, pivot.y - w * 0.068f)
                val elbow = Offset(pivot.x, pivot.y + w * 0.232f)
                val headshellTop = Offset(pivot.x - w * 0.034f, pivot.y + w * 0.308f)
                val stylusTip = Offset(pivot.x - w * 0.050f, pivot.y + w * 0.352f)

                val armPath = Path().apply {
                    moveTo(tail.x, tail.y)
                    lineTo(elbow.x, elbow.y)
                    lineTo(headshellTop.x, headshellTop.y)
                }
                val shadowPath = Path().apply {
                    moveTo(tail.x + shadowDelta.x, tail.y + shadowDelta.y)
                    lineTo(elbow.x + shadowDelta.x, elbow.y + shadowDelta.y)
                    lineTo(headshellTop.x + shadowDelta.x, headshellTop.y + shadowDelta.y)
                }

                // Soft cast shadow under tonearm
                drawPath(
                    path = shadowPath,
                    color = Color(0x55000000),
                    style = Stroke(width = w * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Main brushed-metallic arm tube
                drawPath(
                    path = armPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFBDB6C8), Color(0xFFF3ECFA), Color(0xFF8F889B)),
                        start = Offset(pivot.x - w * 0.02f, tail.y),
                        end = Offset(pivot.x + w * 0.02f, headshellTop.y)
                    ),
                    style = Stroke(width = w * 0.017f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Specular highlight along center of arm tube
                drawPath(
                    path = armPath,
                    color = Color(0x88FFFFFF),
                    style = Stroke(width = w * 0.0045f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Rear counterweight cylinder
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF2B2833), Color(0xFF564F64), Color(0xFF1F1C26)),
                        startX = tail.x - w * 0.022f,
                        endX = tail.x + w * 0.022f
                    ),
                    topLeft = Offset(tail.x - w * 0.022f, tail.y - w * 0.026f),
                    size = Size(w * 0.044f, w * 0.046f),
                    cornerRadius = CornerRadius(w * 0.01f, w * 0.01f)
                )

                // Angled cartridge headshell & stylus needle
                rotate(degrees = 24f, pivot = headshellTop) {
                    val shellW = w * 0.036f
                    val shellH = w * 0.062f
                    drawRoundRect(
                        color = Color(0x55000000),
                        topLeft = Offset(headshellTop.x - shellW / 2f + shadowDelta.x * 0.7f, headshellTop.y - w * 0.006f + shadowDelta.y * 0.7f),
                        size = Size(shellW, shellH),
                        cornerRadius = CornerRadius(w * 0.010f, w * 0.010f)
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF3E384B), Color(0xFF1E1B26)),
                            startY = headshellTop.y,
                            endY = headshellTop.y + shellH
                        ),
                        topLeft = Offset(headshellTop.x - shellW / 2f, headshellTop.y - w * 0.006f),
                        size = Size(shellW, shellH),
                        cornerRadius = CornerRadius(w * 0.010f, w * 0.010f)
                    )
                    drawRoundRect(
                        color = Color(0x88DFB5FF),
                        topLeft = Offset(headshellTop.x - shellW / 2f, headshellTop.y - w * 0.006f),
                        size = Size(shellW, shellH),
                        cornerRadius = CornerRadius(w * 0.010f, w * 0.010f),
                        style = Stroke(width = w * 0.003f)
                    )
                    // Finger lift tab on outer edge of headshell
                    drawLine(
                        color = Color(0xFFE7DEEE),
                        start = Offset(headshellTop.x + shellW / 2f, headshellTop.y + shellH * 0.42f),
                        end = Offset(headshellTop.x + shellW / 2f + w * 0.020f, headshellTop.y + shellH * 0.30f),
                        strokeWidth = w * 0.0065f,
                        cap = StrokeCap.Round
                    )
                    // Glowing stylus tip indicator
                    drawCircle(
                        color = if (playing) Color(0xFFFFC570) else VinylColors.Accent.copy(alpha = 0.75f),
                        radius = w * 0.0065f,
                        center = Offset(headshellTop.x, headshellTop.y + shellH * 0.76f)
                    )
                }

                // Subtle contact shimmer under stylus when playing
                if (playing) {
                    drawCircle(
                        color = Color(0x55FFC570),
                        radius = w * 0.016f,
                        center = stylusTip
                    )
                }
            }

            // Stationary metallic pivot gimbal base
            val baseR = w * 0.062f
            drawCircle(Color(0x66000000), baseR * 1.12f, center = pivot + Offset(0f, w * 0.008f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF474156), Color(0xFF211E29), Color(0xFF131118)),
                    center = pivot - Offset(baseR * 0.25f, baseR * 0.25f),
                    radius = baseR * 1.3f
                ),
                radius = baseR,
                center = pivot
            )
            drawCircle(
                color = Color(0x77DFB5FF),
                radius = baseR,
                center = pivot,
                style = Stroke(width = w * 0.0038f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF6EFFC), Color(0xFF8C849A)),
                    center = pivot - Offset(baseR * 0.18f, baseR * 0.18f),
                    radius = baseR * 0.65f
                ),
                radius = baseR * 0.46f,
                center = pivot
            )
            drawCircle(Color(0xFF1A1722), baseR * 0.18f, center = pivot)
        }
    }
}
