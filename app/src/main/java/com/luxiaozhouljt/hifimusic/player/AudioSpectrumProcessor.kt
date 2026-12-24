package com.luxiaozhouljt.hifimusic.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bit-perfect passthrough Media3 [BaseAudioProcessor] that inspects real decoded PCM samples
 * inside ExoPlayer's audio sink — requiring ZERO RECORD_AUDIO permission — to drive:
 * - Real-time 16-band logarithmic frequency spectrum bars (64-point FFT)
 * - Real-time stereo Left / Right analog VU meter levels
 */
@OptIn(UnstableApi::class)
class AudioSpectrumProcessor(
    private val onTelemetry: (AudioTelemetry) -> Unit
) : BaseAudioProcessor() {

    private var channelCount = 2
    private var encoding = C.ENCODING_PCM_16BIT

    private val fftSize = 64
    private val ringMono = FloatArray(fftSize)
    private var ringCursor = 0

    private val fftRe = FloatArray(fftSize)
    private val fftIm = FloatArray(fftSize)
    private val hannWindow = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }

    private val smoothBands = FloatArray(16)
    private var smoothLeftVu = 0f
    private var smoothRightVu = 0f
    private var lastEmitNs = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) {
            // Gracefully bypass exotic passthrough formats without breaking playback
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        encoding = enc
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        // Only run 64-point FFT analysis when the Now Playing waveform visualizer is visibly active
        if (PlaybackServiceBridge.hasSpectrumObservers) {
            analyzeBuffer(inputBuffer.duplicate().order(inputBuffer.order()))
        }

        val balance = PlaybackServiceBridge.stereoBalanceValue
        val outputBuffer = replaceOutputBuffer(remaining)

        if (channelCount == 2 && abs(balance) >= 0.005f) {
            val leftGain = if (balance > 0f) (1f - balance).coerceIn(0f, 1f) else 1f
            val rightGain = if (balance < 0f) (1f + balance).coerceIn(0f, 1f) else 1f
            if (encoding == C.ENCODING_PCM_FLOAT) {
                while (inputBuffer.remaining() >= 8) {
                    val l = (inputBuffer.getFloat() * leftGain).coerceIn(-1f, 1f)
                    val r = (inputBuffer.getFloat() * rightGain).coerceIn(-1f, 1f)
                    outputBuffer.putFloat(l)
                    outputBuffer.putFloat(r)
                }
            } else {
                while (inputBuffer.remaining() >= 4) {
                    val l = (inputBuffer.getShort() * leftGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    val r = (inputBuffer.getShort() * rightGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    outputBuffer.putShort(l)
                    outputBuffer.putShort(r)
                }
            }
            if (inputBuffer.hasRemaining()) {
                outputBuffer.put(inputBuffer)
            }
        } else {
            outputBuffer.put(inputBuffer)
        }
        outputBuffer.flip()
    }

    override fun onFlush() {
        resetMeters()
    }

    override fun onReset() {
        resetMeters()
    }

    private fun resetMeters() {
        ringMono.fill(0f)
        smoothBands.fill(0f)
        smoothLeftVu = 0f
        smoothRightVu = 0f
        ringCursor = 0
        onTelemetry(AudioTelemetry.SILENT)
    }

    private fun analyzeBuffer(slice: ByteBuffer) {
        val nowNs = System.nanoTime()
        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameBytes = bytesPerSample * channelCount
        if (frameBytes <= 0 || slice.remaining() < frameBytes) return

        val totalFrames = slice.remaining() / frameBytes
        val step = (totalFrames / 64).coerceAtLeast(1)

        var sumSqL = 0.0
        var sumSqR = 0.0
        var count = 0
        val basePos = slice.position()

        var frame = 0
        while (frame < totalFrames) {
            val offset = basePos + frame * frameBytes
            val sampleL = readSampleNormalized(slice, offset)
            val sampleR = if (channelCount >= 2) {
                readSampleNormalized(slice, offset + bytesPerSample)
            } else {
                sampleL
            }
            sumSqL += (sampleL * sampleL).toDouble()
            sumSqR += (sampleR * sampleR).toDouble()
            count++

            ringMono[ringCursor] = (sampleL + sampleR) * 0.5f
            ringCursor = (ringCursor + 1) % fftSize

            frame += step
        }

        // Throttle UI telemetry emissions to ~30 FPS
        if (nowNs - lastEmitNs < 32_000_000L || count == 0) return
        lastEmitNs = nowNs

        val rmsL = sqrt(sumSqL / count).toFloat()
        val rmsR = sqrt(sumSqR / count).toFloat()

        val targetL = rmsToVu(rmsL)
        val targetR = rmsToVu(rmsR)
        smoothLeftVu = smoothValue(smoothLeftVu, targetL, attack = 0.55f, release = 0.18f)
        smoothRightVu = smoothValue(smoothRightVu, targetR, attack = 0.55f, release = 0.18f)

        // Compute 64-point Radix-2 FFT on windowed mono ring buffer
        for (i in 0 until fftSize) {
            val idx = (ringCursor + i) % fftSize
            fftRe[i] = ringMono[idx] * hannWindow[i]
            fftIm[i] = 0f
        }
        fft64InPlace(fftRe, fftIm)

        // Map bins 1..32 logarithmically into 16 aesthetic Hi-Fi spectrum bands
        val binRanges = intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 10, 12, 14, 17, 20, 23, 27, 31, 32)
        val outBands = ArrayList<Float>(16)
        for (b in 0 until 16) {
            val lo = binRanges[b]
            val hi = binRanges[b + 1].coerceAtLeast(lo + 1).coerceAtMost(fftSize / 2)
            var peakMag = 0f
            for (k in lo until hi) {
                val mag = sqrt((fftRe[k] * fftRe[k] + fftIm[k] * fftIm[k]).toDouble()).toFloat() / (fftSize * 0.35f)
                if (mag > peakMag) peakMag = mag
            }
            // Gentle perceptual tilt boost for upper harmonics
            val tilt = 1f + b * 0.08f
            val dbNorm = ((ln((peakMag * tilt * 18f) + 1f)) / ln(19f)).coerceIn(0f, 1f)
            smoothBands[b] = smoothValue(smoothBands[b], dbNorm, attack = 0.62f, release = 0.22f)
            outBands.add(smoothBands[b])
        }

        onTelemetry(
            AudioTelemetry(
                bands = outBands,
                leftVu = smoothLeftVu,
                rightVu = smoothRightVu
            )
        )
    }

    private fun readSampleNormalized(buf: ByteBuffer, byteOffset: Int): Float {
        return if (encoding == C.ENCODING_PCM_FLOAT) {
            buf.getFloat(byteOffset).coerceIn(-1f, 1f)
        } else {
            buf.getShort(byteOffset) / 32768f
        }
    }

    private fun rmsToVu(rms: Float): Float {
        if (rms <= 0.0005f) return 0f
        // Map roughly -42dBFS..0dBFS onto 0..1 with realistic VU ballistics
        val db = (20.0 * kotlin.math.log10(rms.toDouble())).toFloat()
        return ((db + 40f) / 38f).coerceIn(0f, 1f)
    }

    private fun smoothValue(current: Float, target: Float, attack: Float, release: Float): Float {
        val factor = if (target > current) attack else release
        return current + (target - current) * factor
    }

    private fun fft64InPlace(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang).toFloat()
            val wLenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                val half = len / 2
                for (k in 0 until half) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + half] * wRe - im[i + k + half] * wIm
                    val vIm = re[i + k + half] * wIm + im[i + k + half] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }
}
