package com.luxiaozhouljt.hifimusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luxiaozhouljt.hifimusic.player.PlaybackServiceBridge
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/**
 * Midnight Echo 56-bar tapered glowing waveform visualizer driven live by [AudioSpectrumProcessor] PCM telemetry.
 * Collects telemetry locally (avoiding root-level recompositions) and automatically pauses FFT when off-screen.
 */
@Composable
fun MidnightWaveformBar(
    progress: Float,
    isPlaying: Boolean,
    seedKey: Int,
    modifier: Modifier = Modifier,
    height: Dp = 32.dp
) {
    DisposableEffect(Unit) {
        PlaybackServiceBridge.acquireSpectrumObserver()
        onDispose {
            PlaybackServiceBridge.releaseSpectrumObserver()
        }
    }

    val telemetry by PlaybackServiceBridge.audioTelemetry.collectAsStateWithLifecycle()

    val barCount = 56
    val smooth = remember { mutableStateListOf<Float>().apply { repeat(barCount) { add(0.12f) } } }

    // Sculpted envelope tapering smoothly to micro-dots at both ends (exact Midnight Echo silhouette)
    val baseEnvelope = remember(seedKey) {
        List(barCount) { idx ->
            val norm = idx.toFloat() / (barCount - 1)
            val taper = sin(norm * Math.PI).toFloat().coerceAtLeast(0f).pow(1.45f)
            val ripple = 0.38f + 0.62f * abs(sin((idx * 0.85 + (seedKey % 19) * 0.37)).toFloat())
            (0.08f + taper * ripple * 0.90f).coerceIn(0.08f, 0.96f)
        }
    }

    LaunchedEffect(telemetry, isPlaying, seedKey) {
        for (i in 0 until barCount) {
            val base = baseEnvelope[i]
            val norm = i.toFloat() / (barCount - 1)
            val edgeMask = sin(norm * Math.PI).toFloat().coerceAtLeast(0f).pow(1.2f)
            val target = if (isPlaying) {
                val bandIdx = (i * 16 / barCount).coerceIn(0, 15)
                val energy = telemetry.bands.getOrElse(bandIdx) { 0f }
                (base * 0.50f + energy * edgeMask * 0.65f).coerceIn(0.08f, 1.0f)
            } else {
                base * 0.56f
            }
            smooth[i] = smooth[i] * 0.52f + target * 0.48f
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val gap = 2.6.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1.7.dp.toPx())
        val centerY = size.height / 2f
        val activeCutoff = (progress.coerceIn(0f, 1f) * barCount)

        for (i in 0 until barCount) {
            val amp = smooth[i].coerceIn(0.08f, 1f)
            val barH = (size.height * amp).coerceAtLeast(2.2.dp.toPx())
            val x = i * (barWidth + gap)
            val topY = centerY - barH / 2f
            val isElapsed = i <= activeCutoff
            val frac = i.toFloat() / (barCount - 1)

            if (isElapsed) {
                val topColor = if (frac < 0.25f) Color(0xFF7B76B8) else VinylColors.ChampagneGold
                val midColor = if (frac < 0.25f) Color(0xFF5D5A8E) else VinylColors.VioletBright
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topColor, midColor, VinylColors.IndigoDeep),
                        startY = topY,
                        endY = topY + barH
                    ),
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            } else {
                val inactiveColor = Color(0xFF3E5278).copy(alpha = 0.58f)
                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}
