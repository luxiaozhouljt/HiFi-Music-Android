package com.luxiaozhouljt.hifimusic.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger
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

data class AudioTelemetry(
    val bands: List<Float> = List(16) { 0f },
    val leftVu: Float = 0f,
    val rightVu: Float = 0f
) {
    companion object {
        val SILENT = AudioTelemetry()
    }
}

@OptIn(UnstableApi::class)
object PlaybackServiceBridge {
    internal val streamRecovery = StreamRecovery()

    private val _networkBytesPerSec = MutableStateFlow(0L)
    val networkBytesPerSec: StateFlow<Long> = _networkBytesPerSec.asStateFlow()

    private val _sleepTimer = MutableStateFlow(SleepTimerState())
    val sleepTimer: StateFlow<SleepTimerState> = _sleepTimer.asStateFlow()

    private val _liveDecodedMeta = MutableStateFlow(LiveDecodedAudioMeta())
    val liveDecodedMeta: StateFlow<LiveDecodedAudioMeta> = _liveDecodedMeta.asStateFlow()

    private val _audioTelemetry = MutableStateFlow(AudioTelemetry.SILENT)
    val audioTelemetry: StateFlow<AudioTelemetry> = _audioTelemetry.asStateFlow()

    private val _stereoBalance = MutableStateFlow(0f)
    val stereoBalance: StateFlow<Float> = _stereoBalance.asStateFlow()

    @Volatile
    var stereoBalanceValue: Float = 0f
        private set

    private val spectrumObserverCount = AtomicInteger(0)

    val hasSpectrumObservers: Boolean
        get() = spectrumObserverCount.get() > 0

    fun acquireSpectrumObserver() {
        spectrumObserverCount.incrementAndGet()
    }

    fun releaseSpectrumObserver() {
        val next = spectrumObserverCount.decrementAndGet()
        if (next <= 0) {
            spectrumObserverCount.set(0)
            _audioTelemetry.value = AudioTelemetry.SILENT
        }
    }

    fun setStereoBalance(balance: Float) {
        val clamped = balance.coerceIn(-1f, 1f)
        stereoBalanceValue = clamped
        _stereoBalance.value = clamped
    }

    @Volatile
    var onSleepTimerCommand: ((SleepTimerMode, Int) -> Unit)? = null

    @Volatile
    var onRefreshNotification: (() -> Unit)? = null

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

    fun updateAudioTelemetry(telemetry: AudioTelemetry) {
        _audioTelemetry.value = telemetry
    }

    fun requestNotificationRefresh() {
        onRefreshNotification?.invoke()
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
