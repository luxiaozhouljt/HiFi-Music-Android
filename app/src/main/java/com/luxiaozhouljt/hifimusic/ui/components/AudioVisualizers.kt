package com.luxiaozhouljt.hifimusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.luxiaozhouljt.hifimusic.player.AudioTelemetry
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import kotlin.math.abs
import kotlin.math.sin

/**
 * Midnight Echo symmetric glowing audio waveform bar driven live by [AudioSpectrumProcessor] PCM telemetry.
 * Elapsed bars glow in electric violet -> starlight cyan gradient; remaining bars sit in cool twilight slate.
 */
@Composable
fun MidnightWaveformBar(
    progress: Float,
    telemetry: AudioTelemetry,
    isPlaying: Boolean,
    seedKey: Int,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp
) {
    val barCount = 46
    val smooth = remember { mutableStateListOf<Float>().apply { repeat(barCount) { add(0.18f) } } }

    // Deterministic sculpted musical envelope per track so paused/quiet passages still look iconic
    val baseEnvelope = remember(seedKey) {
        List(barCount) { idx ->
            val norm = idx.toFloat() / (barCount - 1)
            val arch = sin(norm * Math.PI).toFloat().coerceAtLeast(0.18f)
            val ripple = 0.55f + 0.45f * abs(sin((idx * 0.78 + (seedKey % 17) * 0.41)).toFloat())
            (arch * ripple).coerceIn(0.14f, 0.92f)
        }
    }

    LaunchedEffect(telemetry, isPlaying, seedKey) {
        for (i in 0 until barCount) {
            val base = baseEnvelope[i]
            val target = if (isPlaying) {
                val bandIdx = (i * 16 / barCount).coerceIn(0, 15)
                val energy = telemetry.bands.getOrElse(bandIdx) { 0f }
                (base * 0.48f + energy * 0.68f).coerceIn(0.14f, 1.0f)
            } else {
                base * 0.58f
            }
            smooth[i] = smooth[i] * 0.55f + target * 0.45f
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2.dp.toPx())
        val centerY = size.height / 2f
        val activeCutoff = (progress.coerceIn(0f, 1f) * barCount)

        for (i in 0 until barCount) {
            val amp = smooth[i].coerceIn(0.12f, 1f)
            val barH = (size.height * amp).coerceAtLeast(4.dp.toPx())
            val x = i * (barWidth + gap)
            val topY = centerY - barH / 2f
            val isElapsed = i <= activeCutoff

            if (isElapsed) {
                val frac = i.toFloat() / barCount.toFloat()
                val glowColor = if (frac < 0.5f) VinylColors.VioletBright else VinylColors.CyanSpark
                // Subtle luminous bloom behind active bars
                drawRoundRect(
                    color = glowColor.copy(alpha = 0.22f),
                    topLeft = Offset(x - 1.dp.toPx(), topY - 1.dp.toPx()),
                    size = Size(barWidth + 2.dp.toPx(), barH + 2.dp.toPx()),
                    cornerRadius = CornerRadius(barWidth, barWidth)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            VinylColors.ChampagneGold,
                            VinylColors.AmberGold,
                            VinylColors.CyanSpark
                        ),
                        startY = topY,
                        endY = topY + barH
                    ),
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            } else {
                drawRoundRect(
                    color = Color(0xFF283050).copy(alpha = 0.72f),
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}
