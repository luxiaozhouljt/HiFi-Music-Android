package com.luxiaozhouljt.hifimusic.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.player.AudioTelemetry
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real-time 16-band glowing Hi-Fi spectrum analyzer with peak-hold dots,
 * driven directly by decoded PCM samples from [AudioSpectrumProcessor] (zero mic permission).
 */
@Composable
fun HiFiSpectrumBars(
    telemetry: AudioTelemetry,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp
) {
    val peaks = remember { mutableStateListOf<Float>().apply { repeat(16) { add(0f) } } }

    LaunchedEffect(telemetry, isPlaying) {
        for (i in 0 until 16) {
            val v = if (isPlaying) telemetry.bands.getOrElse(i) { 0f } else 0f
            val prev = peaks[i]
            peaks[i] = if (v >= prev) v else (prev - 0.045f).coerceAtLeast(v)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val count = 16
        val gap = 6.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(3f)
        val maxH = size.height - 6.dp.toPx()

        for (i in 0 until count) {
            val level = if (isPlaying) telemetry.bands.getOrElse(i) { 0f }.coerceIn(0f, 1f) else 0f
            val peak = peaks[i].coerceIn(0f, 1f)
            val x = i * (barWidth + gap)
            val barH = (maxH * level).coerceAtLeast(3.dp.toPx())
            val topY = size.height - barH

            // Background ghost rail
            drawRoundRect(
                color = VinylColors.HairlineBorder.copy(alpha = 0.42f),
                topLeft = Offset(x, 4.dp.toPx()),
                size = Size(barWidth, maxH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )

            // Active glowing gold-to-copper gradient bar
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        VinylColors.ChampagneGold,
                        VinylColors.AmberGold,
                        VinylColors.WarmCopper
                    ),
                    startY = topY,
                    endY = size.height
                ),
                topLeft = Offset(x, topY),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )

            // Peak-hold luminous dot
            if (peak > 0.06f) {
                val peakY = (size.height - maxH * peak - 3.dp.toPx()).coerceAtLeast(2.dp.toPx())
                drawRoundRect(
                    color = VinylColors.ChampagneGold.copy(alpha = 0.92f),
                    topLeft = Offset(x, peakY),
                    size = Size(barWidth, 2.2.dp.toPx()),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
    }
}

/**
 * Vintage luxury dual-channel (L/R) analog VU meter with warm amber lamp backlight,
 * curved dB markings (-20 to +3 dB), crimson peak zone, and real stereo PCM RMS needles.
 */
@Composable
fun DualAnalogVuMeter(
    telemetry: AudioTelemetry,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val leftLevel = if (isPlaying) telemetry.leftVu.coerceIn(0f, 1f) else 0f
    val rightLevel = if (isPlaying) telemetry.rightVu.coerceIn(0f, 1f) else 0f

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SingleVuGauge(
            channelLabel = "L · CH",
            level = leftLevel,
            modifier = Modifier.weight(1f)
        )
        SingleVuGauge(
            channelLabel = "R · CH",
            level = rightLevel,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SingleVuGauge(
    channelLabel: String,
    level: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF14110D),
        border = BorderStroke(0.9.dp, VinylColors.AmberGold.copy(alpha = 0.36f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                val w = size.width
                val h = size.height
                val pivot = Offset(w / 2f, h * 1.18f)
                val arcRadius = w * 0.44f

                // Warm analog lamp glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x45E5A93B),
                            Color(0x12E5A93B),
                            Color.Transparent
                        ),
                        center = Offset(w / 2f, h * 0.45f),
                        radius = w * 0.55f
                    ),
                    radius = w * 0.55f,
                    center = Offset(w / 2f, h * 0.45f)
                )

                // Safe scale arc (-20 dB .. 0 dB)
                val startDeg = -134f
                val totalSweep = 88f
                val redStartFrac = 0.74f

                drawArc(
                    color = VinylColors.ChampagneGold.copy(alpha = 0.45f),
                    startAngle = startDeg,
                    sweepAngle = totalSweep * redStartFrac,
                    useCenter = false,
                    topLeft = Offset(pivot.x - arcRadius, pivot.y - arcRadius),
                    size = Size(arcRadius * 2f, arcRadius * 2f),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )

                // Crimson overload arc (0 .. +3 dB)
                drawArc(
                    color = VinylColors.ErrorCrimson.copy(alpha = 0.85f),
                    startAngle = startDeg + totalSweep * redStartFrac,
                    sweepAngle = totalSweep * (1f - redStartFrac),
                    useCenter = false,
                    topLeft = Offset(pivot.x - arcRadius, pivot.y - arcRadius),
                    size = Size(arcRadius * 2f, arcRadius * 2f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Tick marks
                val ticks = 9
                for (t in 0..ticks) {
                    val frac = t / ticks.toFloat()
                    val deg = startDeg + totalSweep * frac
                    val rad = deg * (PI / 180.0)
                    val innerR = arcRadius - 6.dp.toPx()
                    val outerR = arcRadius + 2.dp.toPx()
                    val tickColor = if (frac >= redStartFrac) VinylColors.ErrorCrimson else VinylColors.ChampagneGold.copy(alpha = 0.7f)
                    drawLine(
                        color = tickColor,
                        start = Offset(pivot.x + (cos(rad) * innerR).toFloat(), pivot.y + (sin(rad) * innerR).toFloat()),
                        end = Offset(pivot.x + (cos(rad) * outerR).toFloat(), pivot.y + (sin(rad) * outerR).toFloat()),
                        strokeWidth = if (t % 2 == 0) 1.6.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Needle
                val needleDeg = startDeg + totalSweep * level.coerceIn(0f, 1f)
                val needleRad = needleDeg * (PI / 180.0)
                val needleLen = arcRadius + 4.dp.toPx()
                val tip = Offset(
                    pivot.x + (cos(needleRad) * needleLen).toFloat(),
                    pivot.y + (sin(needleRad) * needleLen).toFloat()
                )
                drawLine(
                    color = if (level >= redStartFrac) VinylColors.ErrorCrimson else VinylColors.ChampagneGold,
                    start = pivot,
                    end = tip,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = VinylColors.AmberGold,
                    radius = 4.dp.toPx(),
                    center = Offset(w / 2f, h - 2.dp.toPx())
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "-20",
                    style = MaterialTheme.typography.labelSmall,
                    color = VinylColors.DimText
                )
                Text(
                    text = "VU · $channelLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = VinylColors.AmberGold
                )
                Text(
                    text = "+3dB",
                    style = MaterialTheme.typography.labelSmall,
                    color = VinylColors.ErrorCrimson
                )
            }
        }
    }
}
