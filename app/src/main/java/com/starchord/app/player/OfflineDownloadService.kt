package com.starchord.app.player

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.starchord.app.VinylApplication
import com.starchord.app.core.model.CellularBitratePolicy
import com.starchord.app.core.model.RemoteServerConfig
import com.starchord.app.core.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

data class OfflineDownloadProgress(
    val active: Boolean = false,
    val label: String = "",
    val completed: Int = 0,
    val total: Int = 0,
    val currentTrackTitle: String = "",
    val currentTrackKey: String? = null,
    val currentTrackArtist: String = "",
    val currentTrackPercent: Int = 0,
    val overallPercent: Int = 0,
    val bytesCached: Long = 0L,
    val totalBytes: Long = 0L,
    val trackKeys: Set<String> = emptySet(),
    val pendingTracks: List<Track> = emptyList()
)

sealed interface OfflineDownloadEvent {
    data class TrackCached(val trackKey: String) : OfflineDownloadEvent
    data class BatchFinished(
        val label: String,
        val succeededCount: Int,
        val totalCount: Int,
        val canceled: Boolean
    ) : OfflineDownloadEvent
}

internal data class OfflineDownloadRequest(
    val label: String,
    val tracks: List<Track>,
    val servers: List<RemoteServerConfig>,
    val offlineQuality: CellularBitratePolicy
)

/**
 * Process-scoped state bridge between [MusicViewModel] and [OfflineDownloadService].
 * Survives Activity / ViewModel destruction so album & playlist offline caching continues
 * cleanly in the background even when no music is playing.
 */
object OfflineDownloadManager {

    private val _progress = MutableStateFlow(OfflineDownloadProgress())
    val progress: StateFlow<OfflineDownloadProgress> = _progress.asStateFlow()

    private val _events = MutableSharedFlow<OfflineDownloadEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<OfflineDownloadEvent> = _events.asSharedFlow()

    private val pendingRequest = AtomicReference<OfflineDownloadRequest?>(null)
    private val activeCancelFlag = AtomicReference<AtomicBoolean?>(null)

    fun enqueue(
        context: Context,
        label: String,
        tracks: List<Track>,
        servers: List<RemoteServerConfig>,
        offlineQuality: CellularBitratePolicy
    ): Boolean {
        if (_progress.value.active) return false
        val remoteOnly = tracks.filter { it.isRemoteStream }.distinctBy { it.stableKey }
        if (remoteOnly.isEmpty()) return false

        val request = OfflineDownloadRequest(
            label = label,
            tracks = remoteOnly,
            servers = servers,
            offlineQuality = offlineQuality
        )
        pendingRequest.set(request)

        val first = remoteOnly.first()
        _progress.value = OfflineDownloadProgress(
            active = true,
            label = label,
            completed = 0,
            total = remoteOnly.size,
            currentTrackTitle = first.title,
            currentTrackKey = first.stableKey,
            currentTrackArtist = first.artist,
            currentTrackPercent = 0,
            overallPercent = 0,
            bytesCached = 0L,
            totalBytes = 0L,
            trackKeys = remoteOnly.map { it.stableKey }.toSet(),
            pendingTracks = remoteOnly
        )

        val intent = Intent(context.applicationContext, OfflineDownloadService::class.java).apply {
            action = OfflineDownloadService.ACTION_START
        }
        runCatching {
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }.onFailure {
            runCatching { context.applicationContext.startService(intent) }
        }
        return true
    }

    fun cancel(context: Context) {
        pendingRequest.set(null)
        activeCancelFlag.get()?.set(true)
        if (_progress.value.active) {
            _progress.value = OfflineDownloadProgress()
        }
        OfflineCacheNotificationHelper.cancel(context.applicationContext)
        val intent = Intent(context.applicationContext, OfflineDownloadService::class.java).apply {
            action = OfflineDownloadService.ACTION_CANCEL
        }
        runCatching { context.applicationContext.startService(intent) }
    }

    internal fun takePendingRequest(): OfflineDownloadRequest? = pendingRequest.getAndSet(null)

    internal fun setActiveCancelFlag(flag: AtomicBoolean?) {
        activeCancelFlag.set(flag)
    }

    internal fun updateProgress(transform: (OfflineDownloadProgress) -> OfflineDownloadProgress) {
        _progress.update(transform)
    }

    internal fun resetProgress() {
        _progress.value = OfflineDownloadProgress()
    }

    internal fun emitEvent(event: OfflineDownloadEvent) {
        _events.tryEmit(event)
    }
}

/**
 * Dedicated foreground service (`foregroundServiceType="dataSync"`) executing explicit offline
 * audio downloads so large albums and playlists keep downloading when backgrounded or locked.
 */
class OfflineDownloadService : Service() {

    companion object {
        const val ACTION_START = "com.starchord.app.action.OFFLINE_DOWNLOAD_START"
        const val ACTION_CANCEL = "com.starchord.app.action.OFFLINE_DOWNLOAD_CANCEL"
        private const val CANCEL_REQUEST_CODE = 4299
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var downloadJob: Job? = null
    private var currentCancelFlag: AtomicBoolean? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                handleCancel()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val request = OfflineDownloadManager.takePendingRequest()
                if (request == null) {
                    if (downloadJob?.isActive != true) {
                        OfflineDownloadManager.resetProgress()
                        stopForegroundAndSelf()
                    }
                    return START_NOT_STICKY
                }
                startBatch(request)
                return START_NOT_STICKY
            }
            else -> {
                if (downloadJob?.isActive != true) stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun buildCancelPendingIntent(): PendingIntent {
        val intent = Intent(this, OfflineDownloadService::class.java).apply {
            action = ACTION_CANCEL
        }
        return PendingIntent.getService(
            this,
            CANCEL_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun startBatch(request: OfflineDownloadRequest) {
        val first = request.tracks.first()
        val cancelPendingIntent = buildCancelPendingIntent()
        val initialNotification = OfflineCacheNotificationHelper.buildProgressNotification(
            context = this,
            currentTrackTitle = first.title,
            completedTracks = 0,
            totalTracks = request.tracks.size,
            currentTrackPercent = 0,
            overallPercent = 0,
            bytesCached = 0L,
            totalBytes = 0L,
            cancelPendingIntent = cancelPendingIntent
        )
        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                OfflineCacheNotificationHelper.NOTIFICATION_ID,
                initialNotification,
                fgsType
            )
        }.onFailure {
            OfflineCacheNotificationHelper.showProgress(
                context = this,
                currentTrackTitle = first.title,
                completedTracks = 0,
                totalTracks = request.tracks.size,
                currentTrackPercent = 0,
                overallPercent = 0,
                bytesCached = 0L,
                totalBytes = 0L,
                cancelPendingIntent = cancelPendingIntent
            )
        }

        val cancelFlag = AtomicBoolean(false)
        currentCancelFlag = cancelFlag
        OfflineDownloadManager.setActiveCancelFlag(cancelFlag)
        val appRepo = (application as? VinylApplication)?.stateRepository

        downloadJob?.cancel()
        downloadJob = serviceScope.launch {
            var okCount = 0
            try {
                okCount = AudioCacheHolder.preCacheTracks(
                    context = applicationContext,
                    tracks = request.tracks,
                    servers = request.servers,
                    offlineQuality = request.offlineQuality,
                    cancelFlag = cancelFlag,
                    onProgress = { upd ->
                        if (!cancelFlag.get()) {
                            OfflineDownloadManager.updateProgress { cur ->
                                cur.copy(
                                    active = true,
                                    completed = upd.completedTracks,
                                    total = upd.totalTracks,
                                    currentTrackTitle = upd.currentTrack.title,
                                    currentTrackKey = upd.currentTrack.stableKey,
                                    pendingTracks = request.tracks.subList(upd.completedTracks, request.tracks.size),
                                    currentTrackArtist = upd.currentTrack.artist,
                                    currentTrackPercent = upd.currentTrackPercent,
                                    overallPercent = upd.overallPercent,
                                    bytesCached = upd.bytesCached,
                                    totalBytes = upd.totalBytes
                                )
                            }
                            OfflineCacheNotificationHelper.showProgress(
                                context = applicationContext,
                                currentTrackTitle = upd.currentTrack.title,
                                completedTracks = upd.completedTracks,
                                totalTracks = upd.totalTracks,
                                currentTrackPercent = upd.currentTrackPercent,
                                overallPercent = upd.overallPercent,
                                bytesCached = upd.bytesCached,
                                totalBytes = upd.totalBytes,
                                cancelPendingIntent = cancelPendingIntent
                            )
                        }
                    },
                    onTrackSucceeded = { finishedTrack ->
                        // Persist atomically directly in AppStateRepository so downloads survive UI destruction
                        runCatching {
                            appRepo?.updateLightState { st ->
                                st.copy(explicitOfflineTrackKeys = st.explicitOfflineTrackKeys + finishedTrack.stableKey)
                            }
                        }
                        OfflineDownloadManager.emitEvent(
                            OfflineDownloadEvent.TrackCached(finishedTrack.stableKey)
                        )
                    }
                )
            } finally {
                val canceled = cancelFlag.get()
                if (currentCancelFlag === cancelFlag) {
                    OfflineDownloadManager.setActiveCancelFlag(null)
                    OfflineDownloadManager.resetProgress()
                    currentCancelFlag = null
                }
                ServiceCompat.stopForeground(this@OfflineDownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                OfflineCacheNotificationHelper.cancel(applicationContext)
                if (!canceled) {
                    OfflineCacheNotificationHelper.showCompleted(
                        context = applicationContext,
                        label = request.label,
                        succeededCount = okCount,
                        totalCount = request.tracks.size
                    )
                }
                OfflineDownloadManager.emitEvent(
                    OfflineDownloadEvent.BatchFinished(
                        label = request.label,
                        succeededCount = okCount,
                        totalCount = request.tracks.size,
                        canceled = canceled
                    )
                )
                stopSelf()
            }
        }
    }

    private fun handleCancel() {
        val activeJob = downloadJob
        currentCancelFlag?.set(true)
        if (activeJob?.isActive == true) {
            // Let startBatch's finally block perform cleanup, emit a single canceled event, and stopSelf()
            activeJob.cancel()
        } else {
            OfflineDownloadManager.setActiveCancelFlag(null)
            OfflineDownloadManager.resetProgress()
            stopForegroundAndSelf()
        }
    }

    private fun stopForegroundAndSelf() {
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        OfflineCacheNotificationHelper.cancel(applicationContext)
        stopSelf()
    }

    override fun onDestroy() {
        currentCancelFlag?.set(true)
        downloadJob?.cancel()
        OfflineDownloadManager.setActiveCancelFlag(null)
        serviceScope.cancel()
        super.onDestroy()
    }
}
