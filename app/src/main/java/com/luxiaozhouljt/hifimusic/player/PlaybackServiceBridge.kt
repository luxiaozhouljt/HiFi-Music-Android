package com.luxiaozhouljt.hifimusic.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

enum class SleepTimerMode {
    OFF,
    COUNTDOWN,
    STOP_AFTER_TRACK
}

data class SleepTimerState(
    val mode: SleepTimerMode = SleepTimerMode.OFF,
    val remainingSeconds: Int = 0
) {
    val isActive: Boolean get() = mode != SleepTimerMode.OFF
}

data class LiveDecodedAudioMeta(
    val sampleRateHz: Int = 0,
    val bitrateKbps: Int = 0,
    val mimeType: String? = null
)

/**
 * Process-scoped reactive bridge connecting [VinylPlaybackService] (background Media3 engine)
 * with UI controllers for network throughput, sleep timer, and decoded track telemetry.
 */
@OptIn(UnstableApi::class)
object PlaybackServiceBridge {

    private val _networkBytesPerSec = MutableStateFlow(0L)
    val networkBytesPerSec: StateFlow<Long> = _networkBytesPerSec.asStateFlow()

    private val _sleepTimer = MutableStateFlow(SleepTimerState())
    val sleepTimer: StateFlow<SleepTimerState> = _sleepTimer.asStateFlow()

    private val _liveDecodedMeta = MutableStateFlow(LiveDecodedAudioMeta())
    val liveDecodedMeta: StateFlow<LiveDecodedAudioMeta> = _liveDecodedMeta.asStateFlow()

    @Volatile
    var onSleepTimerCommand: ((SleepTimerMode, Int) -> Unit)? = null

    private val windowBytes = AtomicLong(0L)
    private val windowStartNs = AtomicLong(System.nanoTime())

    val transferListener: TransferListener = object : TransferListener {
        override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit

        override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            if (isNetwork) {
                windowBytes.set(0L)
                windowStartNs.set(System.nanoTime())
            }
        }

        override fun onBytesTransferred(
            source: DataSource,
            dataSpec: DataSpec,
            isNetwork: Boolean,
            bytesTransferred: Int
        ) {
            if (!isNetwork || bytesTransferred <= 0) return
            val accumulated = windowBytes.addAndGet(bytesTransferred.toLong())
            val now = System.nanoTime()
            val elapsedMs = (now - windowStartNs.get()) / 1_000_000L
            if (elapsedMs >= 450L) {
                val bps = (accumulated * 1000L) / elapsedMs.coerceAtLeast(1L)
                _networkBytesPerSec.value = bps
                windowBytes.set(0L)
                windowStartNs.set(now)
            }
        }

        override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            if (isNetwork) {
                _networkBytesPerSec.value = 0L
                windowBytes.set(0L)
            }
        }
    }

    fun resetNetworkSpeed() {
        _networkBytesPerSec.value = 0L
        windowBytes.set(0L)
    }

    fun updateSleepTimer(state: SleepTimerState) {
        _sleepTimer.value = state
    }

    fun updateLiveDecodedMeta(meta: LiveDecodedAudioMeta) {
        _liveDecodedMeta.value = meta
    }

    fun requestSleepTimer(mode: SleepTimerMode, minutes: Int = 0) {
        onSleepTimerCommand?.invoke(mode, minutes) ?: run {
            _sleepTimer.value = when (mode) {
                SleepTimerMode.OFF -> SleepTimerState()
                SleepTimerMode.COUNTDOWN -> SleepTimerState(SleepTimerMode.COUNTDOWN, minutes * 60)
                SleepTimerMode.STOP_AFTER_TRACK -> SleepTimerState(SleepTimerMode.STOP_AFTER_TRACK, 0)
            }
        }
    }
}
