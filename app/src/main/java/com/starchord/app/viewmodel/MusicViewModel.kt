package com.starchord.app.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.starchord.app.BuildConfig
import com.starchord.app.VinylApplication
import com.starchord.app.core.library.LatestTaskRunner
import com.starchord.app.core.library.RequestSequenceGuard
import com.starchord.app.core.library.TrackLibraryEngine
import com.starchord.app.core.lyrics.LrcParser
import com.starchord.app.core.model.AlbumGroup
import com.starchord.app.core.model.ArtistGroup
import com.starchord.app.core.model.CellularBitratePolicy
import com.starchord.app.core.model.OfflineCacheLimitPolicy
import com.starchord.app.core.model.ParsedLyrics
import com.starchord.app.core.model.PlaybackMode
import com.starchord.app.core.model.QueueState
import com.starchord.app.core.model.RemoteServerConfig
import com.starchord.app.core.model.RemoteServerType
import com.starchord.app.core.model.Track
import com.starchord.app.core.model.TrackSourceType
import com.starchord.app.core.model.UserPlaylist
import com.starchord.app.core.playlist.PlaylistParser
import com.starchord.app.core.portal.AppReleaseInfo
import com.starchord.app.core.portal.CloudPortalConfig
import com.starchord.app.core.portal.PortalProtocol
import com.starchord.app.core.queue.PlaybackQueueEngine
import com.starchord.app.core.remote.SubsonicProtocol
import com.starchord.app.core.text.MojibakeRepair
import com.starchord.app.data.FeedbackCategory
import com.starchord.app.data.FeedbackClient
import com.starchord.app.data.FeedbackSubmitResult
import com.starchord.app.data.LocalMusicScanner
import com.starchord.app.data.NetworkQualityDetector
import com.starchord.app.data.PersistedAppState
import com.starchord.app.data.PortalClient
import com.starchord.app.data.RemoteAuthRegistry
import com.starchord.app.data.RemoteLibraryClient
import com.starchord.app.data.ServerConnectionTestResult
import com.starchord.app.player.AudioCacheHolder
import com.starchord.app.player.CacheStats
import com.starchord.app.player.EqualizerUiState
import com.starchord.app.player.HardwareEqualizerManager
import com.starchord.app.player.LiveDecodedAudioMeta
import com.starchord.app.player.ONLINE_TRANSCODE
import com.starchord.app.player.OfflineDownloadEvent
import com.starchord.app.player.OfflineDownloadManager
import com.starchord.app.player.OfflineDownloadProgress
import com.starchord.app.player.OriginalQualityOffer
import com.starchord.app.player.PlaybackServiceBridge
import com.starchord.app.player.SleepTimerMode
import com.starchord.app.player.SleepTimerState
import com.starchord.app.player.StreamRecoveryState
import com.starchord.app.player.VinylPlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class PlaybackErrorCategory {
    NETWORK_OR_MISSING,
    DECODE_OR_FORMAT,
    UNKNOWN
}

data class PlaybackErrorUi(
    val category: PlaybackErrorCategory,
    val title: String,
    val detail: String,
    val trackKey: String?
)

typealias OfflinePreCacheProgress = OfflineDownloadProgress

data class PlaybackProgressState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val networkBytesPerSec: Long = 0L
)

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val availableRelease: AppReleaseInfo? = null,
    val showPrompt: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val readyApkPath: String? = null,
    val pendingAutoInstallPath: String? = null,
    val errorMessage: String? = null
) {
    val progressFraction: Float?
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}

data class MusicUiState(
    val isInitializing: Boolean = true,
    val showLaunchSplash: Boolean = true,
    val localTracks: List<Track> = emptyList(),
    val remoteTracks: List<Track> = emptyList(),
    val importedTracks: List<Track> = emptyList(),
    val allTracks: List<Track> = emptyList(),
    val trackByKey: Map<String, Track> = emptyMap(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val recentTrackKeys: List<String> = emptyList(),
    val favoriteTracks: List<Track> = emptyList(),
    val recentTracks: List<Track> = emptyList(),
    val dailyPicks: List<Track> = emptyList(),
    val allDiscoveredFolders: List<String> = emptyList(),

    val hasLocalPermission: Boolean = false,
    val isScanningLocal: Boolean = false,
    val localMinDurationMs: Long = 15_000L,
    val excludedFolders: Set<String> = emptySet(),

    val remoteServers: List<RemoteServerConfig> = emptyList(),
    val serverStatuses: Map<String, ServerConnectionTestResult> = emptyMap(),
    val syncingServerIds: Set<String> = emptySet(),
    val isOnWifi: Boolean = true,

    val queueState: QueueState = QueueState(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val playbackError: PlaybackErrorUi? = null,
    val recovery: StreamRecoveryState = StreamRecoveryState(),
    val liveDecodedMeta: LiveDecodedAudioMeta = LiveDecodedAudioMeta(),

    val currentLyrics: ParsedLyrics = ParsedLyrics(),
    val isLoadingLyrics: Boolean = false,

    val favoriteKeys: Set<String> = emptySet(),
    val playlists: List<UserPlaylist> = emptyList(),

    val searchQuery: String = "",
    val searchResults: List<Track> = emptyList(),
    val isSearching: Boolean = false,

    val equalizer: EqualizerUiState = EqualizerUiState(),
    val stereoBalance: Float = 0f,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val cacheStats: CacheStats = CacheStats(),
    val cachedTrackKeys: Set<String> = emptySet(),
    val offlineCacheQuality: CellularBitratePolicy = CellularBitratePolicy.RAW_LOSSLESS,
    val offlineCacheLimit: OfflineCacheLimitPolicy = OfflineCacheLimitPolicy.GB_2,
    val preCacheProgress: OfflinePreCacheProgress = OfflinePreCacheProgress(),
    val isClearingCache: Boolean = false,
    val feedbackEndpointUrl: String = "",
    val isSubmittingFeedback: Boolean = false,
    val cloudPortalConfig: CloudPortalConfig = CloudPortalConfig(),
    val isLoadingCloudConfig: Boolean = false,
    val isAuthenticatingCloud: Boolean = false,
    val appUpdate: AppUpdateUiState = AppUpdateUiState(),

    val bannerMessage: String? = null
) {
    val currentTrack: Track? get() = queueState.currentTrack
    val managedCloudServer: RemoteServerConfig?
        get() = remoteServers.firstOrNull { it.isManagedCloud || it.id == PortalProtocol.BUILTIN_CLOUD_SERVER_ID }
    private val currentServer: RemoteServerConfig?
        get() = remoteServers.firstOrNull { it.id == currentTrack?.remoteServerId }
    val usingOriginalOnce: Boolean
        get() = recovery.playingOriginalKey != null && recovery.playingOriginalKey == currentTrack?.stableKey
    val playbackQualityKbps: Int? get() = if (usingOriginalOnce) 0 else currentServer?.playbackOverride?.bitrateKbps
    val originalOffer: OriginalQualityOffer? get() = recovery.offer?.takeIf {
        it.trackKey == currentTrack?.stableKey && it.trackKey !in cachedTrackKeys && currentServer != null
    }
    val wifiQualityKbps: Int get() = currentServer?.wifiPolicy?.bitrateKbps ?: 0
    val cellularQualityKbps: Int get() = currentServer?.cellularPolicy?.bitrateKbps ?: 192
}

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VinylApplication
    private val stateRepo = app.stateRepository
    private val queueEngine = PlaybackQueueEngine()

    private val searchRunner = LatestTaskRunner<List<Track>>(viewModelScope)
    private val scanGuard = RequestSequenceGuard()
    private val lyricGuard = RequestSequenceGuard()
    private val remoteSyncGuards = ConcurrentHashMap<String, RequestSequenceGuard>()

    private var scanJob: Job? = null
    private var lyricJob: Job? = null
    private var progressJob: Job? = null
    private var foregroundSyncJob: Job? = null
    private var eqSaveJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var dailyPickDaySeed: Long = 0L
    private var dailyBatchOffset: Int = 0
    private var dailyPickKeys: List<String> = emptyList()

    private var mediaController: MediaController? = null
    private var persistedCache = PersistedAppState()
    private var isInternalMediaSync = false
    private var lastSavedPosMs = 0L
    private var transcodeSeekOffsetMs = 0L
    private var lastAutoSyncAtMs = 0L
    private var lastForegroundProbeAtMs = 0L
    private var lastStarredPollAtMs = 0L
    private var lastWebDavPollAtMs = 0L
    private var lastLocalFavoriteEditAtMs = 0L
    private var isAppInForeground = false
    private var consecutiveProbeFailures = 0
    private var dismissedUpdateVersionCodeInSession = 0
    private val lastObservedScanVersions = ConcurrentHashMap<String, String>()
    private val activeSyncServerIds = ConcurrentHashMap.newKeySet<String>()
    private var queueOnWifi: Boolean? = null
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            viewModelScope.launch {
                refreshQueuedQuality()
                if (isAppInForeground && !_uiState.value.isInitializing &&
                    (System.currentTimeMillis() - lastForegroundProbeAtMs) >= NETWORK_RECOVER_PROBE_COOLDOWN_MS
                ) {
                    consecutiveProbeFailures = 0
                    pollRemoteServersLightweight(forceStarred = false)
                }
            }
        }

        override fun onLost(network: Network) {
            viewModelScope.launch { refreshQueuedQuality() }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            viewModelScope.launch {
                if (connectivity?.activeNetwork == network) refreshQueuedQuality()
            }
        }
    }

    private val _uiState = MutableStateFlow(
        MusicUiState(
            hasLocalPermission = LocalMusicScanner.hasAudioPermission(application),
            isOnWifi = NetworkQualityDetector.isOnUnmeteredWifi(application)
        )
    )
    val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()

    private val _playbackProgress = MutableStateFlow(PlaybackProgressState())
    val playbackProgress: StateFlow<PlaybackProgressState> = _playbackProgress.asStateFlow()

    init {
        observeServiceBridges()
        runCatching { connectivity?.registerDefaultNetworkCallback(networkCallback) }
        initializeAppAndPlayer()
    }

    // Queue URLs are generated in advance. Don't keep using Wi-Fi URLs when the phone
    // switches to mobile data, or disturb local playback and a user-approved original.
    private fun refreshQueuedQuality() {
        val controller = mediaController ?: return
        val wifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
        val oldWifi = queueOnWifi ?: return
        if (wifi == oldWifi) return
        queueOnWifi = wifi
        _uiState.update { it.copy(isOnWifi = wifi) }
        val state = _uiState.value
        val track = state.currentTrack ?: return
        val changed = state.remoteServers.filter { it.streamPolicy(oldWifi) != it.streamPolicy(wifi) }
            .map { it.id }.toSet()
        if (changed.isEmpty()) return
        fun needsUpdate(t: Track) = t.sourceType == TrackSourceType.NAVIDROME_SUBSONIC &&
            t.remoteServerId in changed && t.stableKey !in state.cachedTrackKeys
        if (!state.usingOriginalOnce && state.playbackError == null && state.originalOffer == null &&
            controller.playbackState != Player.STATE_ENDED && needsUpdate(track)
        ) {
            syncQueueToController(state.queueState, currentEffectivePositionMs(), controller.playWhenReady)
        } else if (state.queueState.tracks.any { it.stableKey != track.stableKey && needsUpdate(it) }) {
            updateControllerQueuePreservingCurrent(state.queueState, refreshUrls = true)
        }
    }

    private fun observeServiceBridges() {
        viewModelScope.launch {
            PlaybackServiceBridge.streamRecovery.state.collect { recovery ->
                _uiState.update { it.copy(recovery = recovery) }
            }
        }
        viewModelScope.launch {
            HardwareEqualizerManager.state.collect { eq ->
                _uiState.update { it.copy(equalizer = eq) }
            }
        }
        viewModelScope.launch {
            PlaybackServiceBridge.sleepTimer.collect { timer ->
                _uiState.update { it.copy(sleepTimer = timer) }
            }
        }
        viewModelScope.launch {
            PlaybackServiceBridge.networkBytesPerSec.collect { bps ->
                val effective = if (_uiState.value.isBuffering && bps > 0L) bps else 0L
                _playbackProgress.update { p ->
                    if (p.networkBytesPerSec == effective) p else p.copy(networkBytesPerSec = effective)
                }
            }
        }
        viewModelScope.launch {
            PlaybackServiceBridge.liveDecodedMeta.collect { meta ->
                _uiState.update { it.copy(liveDecodedMeta = meta) }
            }
        }
        viewModelScope.launch {
            PlaybackServiceBridge.stereoBalance.collect { bal ->
                _uiState.update { it.copy(stereoBalance = bal) }
            }
        }
        viewModelScope.launch {
            OfflineDownloadManager.progress.collect { dlProgress ->
                _uiState.update { it.copy(preCacheProgress = dlProgress) }
            }
        }
        viewModelScope.launch {
            OfflineDownloadManager.events.collect { event ->
                when (event) {
                    is OfflineDownloadEvent.TrackCached -> {
                        val nextExplicit = persistedCache.explicitOfflineTrackKeys + event.trackKey
                        persistedCache = persistedCache.copy(explicitOfflineTrackKeys = nextExplicit)
                        val updatedCachedKeys = withContext(Dispatchers.IO) {
                            AudioCacheHolder.findCachedTrackKeys(app, _uiState.value.allTracks, nextExplicit)
                        }
                        val stats = AudioCacheHolder.computeCacheStats(app)
                        _uiState.update { cur ->
                            cur.copy(cachedTrackKeys = updatedCachedKeys, cacheStats = stats)
                        }
                    }
                    is OfflineDownloadEvent.BatchFinished -> {
                        val cachedKeys = withContext(Dispatchers.IO) {
                            AudioCacheHolder.findCachedTrackKeys(
                                app,
                                _uiState.value.allTracks,
                                persistedCache.explicitOfflineTrackKeys
                            )
                        }
                        val stats = AudioCacheHolder.computeCacheStats(app)
                        val msg = if (event.canceled) {
                            "已取消离线缓存"
                        } else {
                            "离线缓存完成「${event.label}」：${event.succeededCount} / ${event.totalCount} 首"
                        }
                        _uiState.update { cur ->
                            cur.copy(
                                cachedTrackKeys = cachedKeys,
                                cacheStats = stats,
                                bannerMessage = msg
                            )
                        }
                    }
                }
            }
        }
    }

    private fun initializeAppAndPlayer() {
        viewModelScope.launch {
            try {
                val loaded = stateRepo.loadWithMeta()
                val saved = loaded.state
                AudioCacheHolder.configureCacheLimit(saved.offlineCacheLimit)
                RemoteAuthRegistry.updateServers(saved.remoteServers)

                HardwareEqualizerManager.configureSavedSettings(
                    enabled = saved.eqEnabled,
                    presetIndex = saved.eqPresetIndex,
                    bandLevelsMb = saved.eqBandLevelsMb,
                    bassBoostEnabled = saved.bassBoostEnabled,
                    bassBoostStrength = saved.bassBoostStrength
                )
                PlaybackServiceBridge.setStereoBalance(saved.stereoBalance)

                data class StartupPreparedState(
                    val restoredRemote: List<Track>,
                    val restoredImported: List<Track>,
                    val merged: List<Track>,
                    val repairedRemoteCatalog: Boolean,
                    val legacyKeysMigrated: Boolean,
                    val migratedFavs: Set<String>,
                    val migratedRecents: List<String>,
                    val migratedOfflineKeys: Set<String>,
                    val migratedPlaylists: List<UserPlaylist>,
                    val migratedState: PersistedAppState,
                    val initialQueue: QueueState,
                    val trackMap: Map<String, Track>,
                    val albums: List<AlbumGroup>,
                    val artists: List<ArtistGroup>,
                    val favTracks: List<Track>,
                    val recentTracks: List<Track>,
                    val dailyPicks: List<Track>
                )

                // Run all mojibake repair, dedup, O(1) key migration, grouping & recommendation work off the main thread
                val prepared = withContext(Dispatchers.Default) {
                    val restoredImported = saved.playlists.flatMap { it.importedTracks }.map(::repairTrackMetadata)
                    val restoredRemoteRaw = saved.remoteTracksCache
                    val restoredRemote = restoredRemoteRaw.map(::repairTrackMetadata)
                    val repairedRemoteCatalog = restoredRemote != restoredRemoteRaw
                    val merged = TrackLibraryEngine.deduplicate(restoredRemote + restoredImported)

                    val migrator = TrackLibraryEngine.LegacyTrackKeyMigrator(merged)
                    val migratedFavs = saved.favoriteKeys.map(migrator::migrate).toSet()
                    val migratedRecents = saved.recentTrackKeys.map(migrator::migrate).distinct()
                    val migratedOfflineKeys = saved.explicitOfflineTrackKeys.map(migrator::migrate).toSet()
                    val migratedPlaylists = saved.playlists.map { pl ->
                        pl.copy(trackKeys = pl.trackKeys.map(migrator::migrate).distinct())
                    }
                    val migratedLyrics = saved.customLyricsByTrackKey.entries.associate { (k, v) ->
                        migrator.migrate(k) to v
                    }
                    val migratedCurrentKey = saved.currentTrackKey?.let(migrator::migrate)

                    val legacyKeysMigrated = migratedFavs != saved.favoriteKeys ||
                        migratedRecents != saved.recentTrackKeys ||
                        migratedOfflineKeys != saved.explicitOfflineTrackKeys ||
                        migratedPlaylists != saved.playlists ||
                        migratedLyrics != saved.customLyricsByTrackKey ||
                        migratedCurrentKey != saved.currentTrackKey

                    val lookupByKey = (merged + saved.queueTracks).associateBy { it.stableKey }
                    val initialQueueTracks = if (saved.queueTrackKeys.isNotEmpty()) {
                        saved.queueTrackKeys
                            .map(migrator::migrate)
                            .mapNotNull { lookupByKey[it] }
                    } else {
                        saved.queueTracks
                    }

                    val migratedState = saved.copy(
                        favoriteKeys = migratedFavs,
                        recentTrackKeys = migratedRecents,
                        explicitOfflineTrackKeys = migratedOfflineKeys,
                        playlists = migratedPlaylists,
                        customLyricsByTrackKey = migratedLyrics,
                        currentTrackKey = migratedCurrentKey,
                        remoteTracksCache = emptyList()
                    )

                    val startIdx = migratedCurrentKey?.let { savedKey ->
                        initialQueueTracks.indexOfFirst { it.stableKey == savedKey }.takeIf { it >= 0 }
                    } ?: 0

                    val initialQueue = if (initialQueueTracks.isNotEmpty()) {
                        queueEngine.setQueue(initialQueueTracks, startIndex = startIdx, mode = saved.playbackMode)
                    } else {
                        QueueState(mode = saved.playbackMode)
                    }

                    val map = merged.associateBy { it.stableKey }
                    val albs = TrackLibraryEngine.groupAlbums(merged)
                    val arts = TrackLibraryEngine.groupArtists(merged)
                    val favs = merged.filter { it.stableKey in migratedFavs }
                    val recs = migratedRecents.mapNotNull { map[it] }
                    val picks = resolveOrBuildDailyPicks(
                        merged = merged,
                        trackMap = map,
                        recentKeys = migratedRecents,
                        favoriteKeys = migratedFavs,
                        playlists = migratedPlaylists,
                        forceRefresh = false
                    )

                    StartupPreparedState(
                        restoredRemote = restoredRemote,
                        restoredImported = restoredImported,
                        merged = merged,
                        repairedRemoteCatalog = repairedRemoteCatalog,
                        legacyKeysMigrated = legacyKeysMigrated,
                        migratedFavs = migratedFavs,
                        migratedRecents = migratedRecents,
                        migratedOfflineKeys = migratedOfflineKeys,
                        migratedPlaylists = migratedPlaylists,
                        migratedState = migratedState,
                        initialQueue = initialQueue,
                        trackMap = map,
                        albums = albs,
                        artists = arts,
                        favTracks = favs,
                        recentTracks = recs,
                        dailyPicks = picks
                    )
                }

                persistedCache = prepared.migratedState

                val initialPos = saved.lastPositionMs.coerceAtLeast(0L)
                val initialDuration = prepared.initialQueue.currentTrack?.durationMs ?: 0L

                _playbackProgress.value = PlaybackProgressState(
                    positionMs = initialPos,
                    durationMs = initialDuration,
                    networkBytesPerSec = 0L
                )

                // Publish restored library immediately so LaunchSplash fades out smoothly into the populated Discovery feed
                _uiState.update {
                    it.copy(
                        isInitializing = false,
                        remoteServers = saved.remoteServers,
                        remoteTracks = prepared.restoredRemote,
                        importedTracks = prepared.restoredImported,
                        allTracks = prepared.merged,
                        trackByKey = prepared.trackMap,
                        albums = prepared.albums,
                        artists = prepared.artists,
                        searchResults = prepared.merged,
                        recentTrackKeys = prepared.migratedRecents,
                        favoriteTracks = prepared.favTracks,
                        recentTracks = prepared.recentTracks,
                        dailyPicks = prepared.dailyPicks,
                        queueState = prepared.initialQueue,
                        playbackSpeed = saved.playbackSpeed.coerceIn(0.5f, 2.0f),
                        favoriteKeys = prepared.migratedFavs,
                        playlists = prepared.migratedPlaylists,
                        localMinDurationMs = saved.localMinDurationMs,
                        excludedFolders = saved.excludedFolders,
                        cachedTrackKeys = prepared.migratedOfflineKeys,
                        offlineCacheQuality = saved.offlineCacheQuality,
                        offlineCacheLimit = saved.offlineCacheLimit,
                        feedbackEndpointUrl = saved.feedbackEndpointUrl,
                        cloudPortalConfig = saved.cloudPortalConfig,
                        stereoBalance = saved.stereoBalance.coerceIn(-1f, 1f),
                        isOnWifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
                    )
                }

                // Persist split v3 files ONLY when genuinely migrating from v2, fixing mojibake, or migrating legacy keys
                if (loaded.migratedFromLegacyV2 || prepared.repairedRemoteCatalog || prepared.legacyKeysMigrated) {
                    launch {
                        if (loaded.migratedFromLegacyV2 || prepared.repairedRemoteCatalog) {
                            runCatching { stateRepo.saveRemoteCatalog(prepared.restoredRemote) }
                        }
                        runCatching { stateRepo.saveLightState(prepared.migratedState) }
                    }
                }

                prepared.initialQueue.currentTrack?.let { loadLyricsFor(it) }

                // Warm SimpleCache & in-memory cache key snapshot on IO BEFORE binding VinylPlaybackService
                // so Service.onCreate() and syncQueueToController() never contend or block on the main thread.
                launch {
                    AudioCacheHolder.warmAndRefreshCompleteCacheKeyMap(app)
                    connectMediaController(
                        initialQueue = prepared.initialQueue,
                        restorePositionMs = initialPos,
                        restoreSpeed = saved.playbackSpeed.coerceAtLeast(0.5f).coerceAtMost(2.0f)
                    )
                }

                // Lightweight ~300B release check after first frame; dialog stays gated behind !showLaunchSplash
                launch {
                    delay(350L)
                    checkForAppUpdate(manual = false)
                }

                // Defer heavier disk cleanup, local scan, and initial silent remote sync until after the launch splash finishes
                launch {
                    delay(1_250L)
                    withContext(Dispatchers.IO) {
                        PortalClient.clearStaleApkCache(app)
                        AudioCacheHolder.purgeUnrequestedAudioCache(app, prepared.migratedOfflineKeys)
                    }
                    val cachedKeys = withContext(Dispatchers.IO) {
                        AudioCacheHolder.findCachedTrackKeys(app, _uiState.value.allTracks, prepared.migratedOfflineKeys)
                    }
                    _uiState.update { it.copy(cachedTrackKeys = cachedKeys) }
                    refreshCacheStats()

                    if (LocalMusicScanner.hasAudioPermission(app)) {
                        scanLocalLibrary(showFeedback = false)
                    }
                    if (saved.remoteServers.any { it.enabled }) {
                        autoSyncRemoteServers(force = true)
                    }
                    refreshCloudPortalConfig(silent = true)
                }
            } finally {
                _uiState.update { if (it.isInitializing) it.copy(isInitializing = false) else it }
            }
        }
    }

    private suspend fun connectMediaController(
        initialQueue: QueueState,
        restorePositionMs: Long,
        restoreSpeed: Float
    ) {
        val token = SessionToken(app, ComponentName(app, VinylPlaybackService::class.java))
        runCatching {
            val controller = MediaController.Builder(app, token).buildAsync().await()
            mediaController = controller
            controller.addListener(controllerListener)

            if (controller.mediaItemCount == 0 && !initialQueue.isEmpty) {
                syncQueueToController(
                    queue = initialQueue,
                    startPositionMs = restorePositionMs,
                    playWhenReady = false
                )
                controller.setPlaybackParameters(PlaybackParameters(restoreSpeed))
            } else if (controller.mediaItemCount > 0) {
                queueOnWifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
                syncStateFromRunningController(controller)
                controller.playerError?.let(controllerListener::onPlayerError)
            }
            startProgressTicker()
        }
    }

    private fun syncStateFromRunningController(controller: MediaController) {
        val mediaId = controller.currentMediaItem?.mediaId
        val queue = _uiState.value.queueState
        val matchedIndex = if (mediaId != null) {
            queue.tracks.indexOfFirst { it.stableKey == mediaId }
        } else {
            -1
        }
        val updatedQueue = if (matchedIndex >= 0) queueEngine.playAt(queue, matchedIndex) else queue
        val offsetMs = extractMediaItemTimeOffsetMs(controller.currentMediaItem)
        transcodeSeekOffsetMs = offsetMs
        val trackDur = updatedQueue.currentTrack?.durationMs ?: 0L
        val dur = if (offsetMs > 0L && trackDur > 0L) trackDur else controller.duration.takeIf { it > 0L } ?: trackDur
        val pos = (offsetMs + controller.currentPosition.coerceAtLeast(0L)).let {
            if (dur > 0L) it.coerceAtMost(dur) else it
        }

        _playbackProgress.update {
            it.copy(positionMs = pos, durationMs = dur)
        }
        _uiState.update {
            it.copy(
                queueState = updatedQueue,
                isPlaying = controller.isPlaying,
                isBuffering = controller.playbackState == Player.STATE_BUFFERING,
                playbackSpeed = controller.playbackParameters.speed.coerceIn(0.5f, 2.0f),
                playbackError = null
            )
        }
        updatedQueue.currentTrack?.let { loadLyricsFor(it) }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null) {
                    val baseOffset = transcodeSeekOffsetMs
                    val rawPos = controller.currentPosition.coerceAtLeast(0L)
                    val trackDur = _uiState.value.currentTrack?.durationMs ?: 0L
                    val dur = if (baseOffset > 0L && trackDur > 0L) {
                        trackDur
                    } else {
                        controller.duration.takeIf { it > 0L } ?: trackDur
                    }
                    val pos = (baseOffset + rawPos).let { if (dur > 0L) it.coerceAtMost(dur) else it }
                    val buffering = controller.playbackState == Player.STATE_BUFFERING
                    _playbackProgress.update { p ->
                        val nextBps = if (buffering) p.networkBytesPerSec else 0L
                        if (p.positionMs == pos && p.durationMs == dur && p.networkBytesPerSec == nextBps) {
                            p
                        } else {
                            p.copy(positionMs = pos, durationMs = dur, networkBytesPerSec = nextBps)
                        }
                    }
                    if (_uiState.value.isBuffering != buffering) {
                        _uiState.update { it.copy(isBuffering = buffering) }
                    }
                    if (controller.isPlaying && kotlin.math.abs(pos - lastSavedPosMs) >= 5_000L) {
                        lastSavedPosMs = pos
                        persistPlaybackContextAsync()
                    }
                }
                delay(250L)
            }
        }
    }

    // ==================== Remote Servers (Navidrome / Subsonic & WebDAV) ====================

    fun saveRemoteServer(
        config: RemoteServerConfig,
        autoSync: Boolean = true,
        customBannerMessage: String? = null
    ) {
        viewModelScope.launch {
            val isNew = _uiState.value.remoteServers.none { it.id == config.id }
            val updated = if (isNew) {
                listOf(config) + _uiState.value.remoteServers
            } else {
                _uiState.value.remoteServers.map { if (it.id == config.id) config else it }
            }
            RemoteAuthRegistry.updateServers(updated)
            mutateAndSaveLightState { it.copy(remoteServers = updated) }
            _uiState.update {
                it.copy(
                    remoteServers = updated,
                    bannerMessage = customBannerMessage ?: "已保存服务器「${config.name}」"
                )
            }
            if (autoSync && config.enabled) {
                syncRemoteServer(config.id)
            }
        }
    }

    fun dismissLaunchSplash() {
        _uiState.update { if (it.showLaunchSplash) it.copy(showLaunchSplash = false) else it }
    }

    fun deleteRemoteServer(serverId: String) {
        viewModelScope.launch {
            val state = _uiState.value
            val updatedServers = state.remoteServers.filterNot { it.id == serverId }
            val removedServerTracks = state.remoteTracks.filter { it.remoteServerId == serverId }
            val remainingRemoteTracks = state.remoteTracks.filterNot { it.remoteServerId == serverId }
            val cleanedFavorites = TrackLibraryEngine.removeServerFavorites(
                currentFavorites = state.favoriteKeys,
                serverId = serverId,
                serverTracks = removedServerTracks
            )
            lastObservedScanVersions.remove(serverId)
            RemoteAuthRegistry.updateServers(updatedServers)

            stateRepo.saveRemoteCatalog(remainingRemoteTracks)
            mutateAndSaveLightState {
                it.copy(remoteServers = updatedServers, favoriteKeys = cleanedFavorites)
            }

            rebuildCombinedLibrary(
                newRemoteTracks = remainingRemoteTracks,
                newServers = updatedServers,
                newFavoriteKeys = cleanedFavorites,
                message = "已移除远程曲库服务器"
            )
        }
    }

    fun testRemoteServer(config: RemoteServerConfig, onResult: (ServerConnectionTestResult) -> Unit) {
        viewModelScope.launch {
            val res = RemoteLibraryClient.testConnection(config)
            _uiState.update { it.copy(serverStatuses = it.serverStatuses + (config.id to res)) }
            onResult(res)
        }
    }

    fun syncAllRemoteServers() {
        val enabledServers = _uiState.value.remoteServers.filter { it.enabled }
        if (enabledServers.isEmpty()) {
            _uiState.update { it.copy(bannerMessage = "尚未配置远程曲库服务器") }
            return
        }
        enabledServers.forEach { syncRemoteServer(it.id) }
    }

    fun autoSyncRemoteServers(force: Boolean = false) {
        val enabledServers = _uiState.value.remoteServers.filter { it.enabled }
        if (enabledServers.isEmpty()) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastAutoSyncAtMs) < AUTO_SYNC_RESUME_COOLDOWN_MS) return
        lastAutoSyncAtMs = now
        lastForegroundProbeAtMs = now
        lastStarredPollAtMs = now
        if (enabledServers.any { it.type == RemoteServerType.WEBDAV }) {
            lastWebDavPollAtMs = now
        }
        enabledServers.forEach { syncRemoteServer(it.id, silent = true) }
    }

    /**
     * Event-driven, completely silent foreground change detector:
     * - Probes `getScanStatus.view` (~150 bytes) on foreground resume (>= 30s cooldown) and network recovery.
     * - Idles at 3 minutes while in foreground, automatically speeding up to 10s only while Navidrome reports
     *   `scanning == true`, and backing off exponentially (6m -> 10m) on consecutive network errors.
     * - Cancels immediately when backgrounded (zero background battery/network drain) and never shows toasts.
     */
    fun onAppForegroundChanged(inForeground: Boolean) {
        isAppInForeground = inForeground
        if (!inForeground) {
            foregroundSyncJob?.cancel()
            foregroundSyncJob = null
            return
        }

        val now = System.currentTimeMillis()
        if (!_uiState.value.isInitializing &&
            PortalProtocol.shouldRunAutoUpdateCheck(
                lastCheckMs = persistedCache.lastUpdateCheckMs,
                nowMs = now,
                cooldownMs = PortalProtocol.FOREGROUND_UPDATE_CHECK_COOLDOWN_MS
            )
        ) {
            checkForAppUpdate(manual = false)
        }

        foregroundSyncJob?.cancel()
        foregroundSyncJob = viewModelScope.launch {
            var anyScanning = false
            if (!_uiState.value.isInitializing &&
                (System.currentTimeMillis() - lastForegroundProbeAtMs) >= FOREGROUND_RESUME_PROBE_COOLDOWN_MS
            ) {
                anyScanning = pollRemoteServersLightweight(forceStarred = true)
            }
            while (isActive) {
                val delayMs = SubsonicProtocol.nextForegroundPollDelayMs(anyScanning, consecutiveProbeFailures)
                delay(delayMs)
                if (!_uiState.value.isInitializing) {
                    anyScanning = pollRemoteServersLightweight(forceStarred = false)
                }
            }
        }
    }

    private suspend fun pollRemoteServersLightweight(forceStarred: Boolean): Boolean {
        val state = _uiState.value
        val enabledServers = state.remoteServers.filter { it.enabled }
        if (enabledServers.isEmpty()) return false

        val now = System.currentTimeMillis()
        lastForegroundProbeAtMs = now

        val starredDue = forceStarred || (now - lastStarredPollAtMs) >= STARRED_POLL_INTERVAL_MS
        val webDavDue = (now - lastWebDavPollAtMs) >= WEBDAV_FOREGROUND_POLL_MS
        var polledStarred = false
        var polledWebDav = false
        var anyScanning = false
        var navidromeAttempted = false
        var navidromeSucceeded = false

        for (server in enabledServers) {
            if (server.id in activeSyncServerIds) continue
            when (server.type) {
                RemoteServerType.NAVIDROME_SUBSONIC -> {
                    navidromeAttempted = true
                    val scanStatus = RemoteLibraryClient.fetchNavidromeScanStatus(server)
                    if (scanStatus != null) {
                        navidromeSucceeded = true
                        if (scanStatus.scanning) {
                            anyScanning = true
                            continue
                        }
                        val prevVersion = lastObservedScanVersions[server.id]
                        val localServerCount = _uiState.value.remoteTracks.count { it.remoteServerId == server.id }
                        val catalogChangedOnServer = if (prevVersion != null) {
                            prevVersion != scanStatus.catalogVersionKey
                        } else {
                            scanStatus.count != localServerCount
                        }
                        lastObservedScanVersions[server.id] = scanStatus.catalogVersionKey
                        if (catalogChangedOnServer) {
                            syncRemoteServer(server.id, silent = true)
                            continue
                        }
                    }

                    val withinFavoriteGrace = (System.currentTimeMillis() - lastLocalFavoriteEditAtMs) < LOCAL_FAVORITE_GRACE_MS
                    if (starredDue && !withinFavoriteGrace) {
                        polledStarred = true
                        val starredIds = RemoteLibraryClient.fetchNavidromeStarredIds(server)
                        if (starredIds != null &&
                            (System.currentTimeMillis() - lastLocalFavoriteEditAtMs) >= LOCAL_FAVORITE_GRACE_MS
                        ) {
                            val currentFavs = _uiState.value.favoriteKeys
                            val updatedFavs = TrackLibraryEngine.mergeServerStarredFavorites(
                                currentFavorites = currentFavs,
                                serverId = server.id,
                                serverStarredSongIds = starredIds
                            )
                            if (updatedFavs != currentFavs) {
                                mutateAndSaveLightState { it.copy(favoriteKeys = updatedFavs) }
                                rebuildCombinedLibrary(newFavoriteKeys = updatedFavs)
                            }
                        }
                    }
                }

                RemoteServerType.WEBDAV -> {
                    if (webDavDue) {
                        polledWebDav = true
                        syncRemoteServer(server.id, silent = true)
                    }
                }
            }
        }

        if (navidromeAttempted) {
            consecutiveProbeFailures = if (navidromeSucceeded) 0 else (consecutiveProbeFailures + 1).coerceAtMost(8)
        }
        if (polledStarred) lastStarredPollAtMs = now
        if (polledWebDav) lastWebDavPollAtMs = now
        return anyScanning
    }

    fun syncRemoteServer(serverId: String, silent: Boolean = false) {
        val server = _uiState.value.remoteServers.firstOrNull { it.id == serverId } ?: return
        if (silent && serverId in activeSyncServerIds) return
        if (!silent && serverId in _uiState.value.syncingServerIds) return
        activeSyncServerIds.add(serverId)
        lastAutoSyncAtMs = System.currentTimeMillis()
        val guard = remoteSyncGuards.getOrPut(serverId) { RequestSequenceGuard() }
        val token = guard.nextToken()
        viewModelScope.launch {
            val onWifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
            _uiState.update {
                it.copy(
                    isOnWifi = onWifi,
                    // Show visible syncing spinner/progress bar ONLY for explicit user-initiated syncs
                    syncingServerIds = if (silent) it.syncingServerIds else it.syncingServerIds + serverId
                )
            }
            try {
                val test = RemoteLibraryClient.testConnection(server)
                _uiState.update { it.copy(serverStatuses = it.serverStatuses + (serverId to test)) }
                if (!test.ok) {
                    if (!silent) {
                        _uiState.update { it.copy(bannerMessage = "连接「${server.name}」失败：${test.detail}") }
                    }
                    return@launch
                }

                // Snapshot scan status before fetching tracks so any scan finishing mid-sync is caught on the next tick.
                val scanBeforeSync = if (server.type == RemoteServerType.NAVIDROME_SUBSONIC) {
                    RemoteLibraryClient.fetchNavidromeScanStatus(server)
                } else {
                    null
                }

                val fetched = RemoteLibraryClient.syncServerTracks(server, isOnWifi = onWifi)
                if (!guard.isCurrent(token)) return@launch

                if (scanBeforeSync != null && !scanBeforeSync.scanning) {
                    lastObservedScanVersions[serverId] = scanBeforeSync.catalogVersionKey
                    consecutiveProbeFailures = 0
                }

                // Bidirectional Navidrome starred favorites pull: restore server-side hearts cleanly
                val serverStarredIds = if (server.type == RemoteServerType.NAVIDROME_SUBSONIC) {
                    RemoteLibraryClient.fetchNavidromeStarredIds(server)
                } else {
                    null
                }
                if (!guard.isCurrent(token)) return@launch
                if (serverStarredIds != null) {
                    lastStarredPollAtMs = System.currentTimeMillis()
                }

                val currentFavs = _uiState.value.favoriteKeys
                var mergedFavorites: Set<String>? = null
                val allowStarredMerge = !silent ||
                    (System.currentTimeMillis() - lastLocalFavoriteEditAtMs) >= LOCAL_FAVORITE_GRACE_MS
                if (serverStarredIds != null && allowStarredMerge) {
                    val updatedFavs = TrackLibraryEngine.mergeServerStarredFavorites(
                        currentFavorites = currentFavs,
                        serverId = serverId,
                        serverStarredSongIds = serverStarredIds
                    )
                    if (updatedFavs != currentFavs) {
                        mutateAndSaveLightState { it.copy(favoriteKeys = updatedFavs) }
                        mergedFavorites = updatedFavs
                    }
                }

                val prevServerTracks = _uiState.value.remoteTracks.filter { it.remoteServerId == serverId }
                val catalogChanged = TrackLibraryEngine.hasServerCatalogChanged(prevServerTracks, fetched)

                if (silent && !catalogChanged && mergedFavorites == null) {
                    return@launch
                }

                val otherServersTracks = _uiState.value.remoteTracks.filterNot { it.remoteServerId == serverId }
                val combinedRemote = TrackLibraryEngine.deduplicate(fetched + otherServersTracks)

                if (catalogChanged) {
                    stateRepo.saveRemoteCatalog(combinedRemote)
                }

                // Automatic/background syncs stay 100% quiet; only explicit manual syncs display a toast banner.
                val syncSummary = when {
                    silent -> null
                    serverStarredIds != null && serverStarredIds.isNotEmpty() ->
                        "已同步「${server.name}」：${fetched.size} 首曲目 · ${serverStarredIds.size} 首红心"
                    else ->
                        "已同步「${server.name}」：共 ${fetched.size} 首曲目"
                }

                rebuildCombinedLibrary(
                    newRemoteTracks = combinedRemote,
                    newFavoriteKeys = mergedFavorites,
                    message = syncSummary
                )
            } catch (t: Throwable) {
                if (!silent) {
                    _uiState.update {
                        it.copy(bannerMessage = "同步「${server.name}」失败：${t.localizedMessage ?: "网络异常"}")
                    }
                }
            } finally {
                if (guard.isCurrent(token)) {
                    activeSyncServerIds.remove(serverId)
                }
                if (!silent) {
                    _uiState.update { it.copy(syncingServerIds = it.syncingServerIds - serverId) }
                }
            }
        }
    }

    fun preCacheTracksOffline(label: String, tracks: List<Track>) {
        if (_uiState.value.preCacheProgress.active) {
            _uiState.update { it.copy(bannerMessage = "可在「我的 → 离线与存储」查看进度") }
            return
        }
        val remoteOnly = tracks.filter { it.isRemoteStream }.distinctBy { it.stableKey }
        if (remoteOnly.isEmpty()) {
            _uiState.update { it.copy(bannerMessage = "当前曲目为本地文件，无需缓存") }
            return
        }
        val state = _uiState.value
        val started = OfflineDownloadManager.enqueue(
            context = app,
            label = label,
            tracks = remoteOnly,
            servers = state.remoteServers,
            offlineQuality = state.offlineCacheQuality
        )
        if (!started) {
            _uiState.update { it.copy(bannerMessage = "可在「我的 → 离线与存储」查看进度") }
            return
        }
        val onWifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
        _uiState.update {
            it.copy(
                isOnWifi = onWifi,
                bannerMessage = if (remoteOnly.size == 1) "开始离线缓存：$label" else "开始离线缓存「$label」（${remoteOnly.size} 首）"
            )
        }
    }

    fun cancelPreCache() {
        if (!_uiState.value.preCacheProgress.active) return
        OfflineDownloadManager.cancel(app)
    }

    fun setOfflineCacheQuality(policy: CellularBitratePolicy) {
        if (_uiState.value.offlineCacheQuality == policy) return
        val label = if (policy == CellularBitratePolicy.RAW_LOSSLESS) "原始音质" else "${policy.bitrateKbps} kbps"
        _uiState.update {
            it.copy(
                offlineCacheQuality = policy,
                bannerMessage = "离线缓存音质已设为：$label"
            )
        }
        viewModelScope.launch {
            mutateAndSaveLightState { it.copy(offlineCacheQuality = policy) }
        }
    }

    fun setOfflineCacheLimit(policy: OfflineCacheLimitPolicy) {
        if (_uiState.value.offlineCacheLimit == policy) return
        AudioCacheHolder.configureCacheLimit(policy)
        _uiState.update {
            it.copy(
                offlineCacheLimit = policy,
                bannerMessage = "离线缓存上限已设为：${policy.label}"
            )
        }
        viewModelScope.launch {
            mutateAndSaveLightState { it.copy(offlineCacheLimit = policy) }
        }
    }

    fun refreshDailyPicks() {
        val state = _uiState.value
        if (state.allTracks.isEmpty()) return
        viewModelScope.launch {
            val nextPicks = withContext(Dispatchers.Default) {
                resolveOrBuildDailyPicks(
                    merged = state.allTracks,
                    trackMap = state.trackByKey,
                    recentKeys = state.recentTrackKeys,
                    favoriteKeys = state.favoriteKeys,
                    playlists = state.playlists,
                    forceRefresh = true
                )
            }
            _uiState.update { it.copy(dailyPicks = nextPicks) }
        }
    }

    fun ensureDailyPicksForToday() {
        val state = _uiState.value
        if (state.allTracks.isEmpty()) return
        val today = LocalDate.now().toEpochDay()
        if (dailyPickDaySeed == today && state.dailyPicks.isNotEmpty()) return
        viewModelScope.launch {
            val picks = withContext(Dispatchers.Default) {
                resolveOrBuildDailyPicks(
                    merged = state.allTracks,
                    trackMap = state.trackByKey,
                    recentKeys = state.recentTrackKeys,
                    favoriteKeys = state.favoriteKeys,
                    playlists = state.playlists,
                    forceRefresh = false
                )
            }
            _uiState.update { it.copy(dailyPicks = picks) }
        }
    }

    fun removeOfflineCacheTrack(track: Track) {
        viewModelScope.launch {
            AudioCacheHolder.removeCachedTrack(app, track)
            val nextExplicit = persistedCache.explicitOfflineTrackKeys - track.stableKey
            mutateAndSaveLightState { it.copy(explicitOfflineTrackKeys = nextExplicit) }
            val cachedKeys = withContext(Dispatchers.IO) {
                AudioCacheHolder.findCachedTrackKeys(app, _uiState.value.allTracks, nextExplicit)
            }
            val stats = AudioCacheHolder.computeCacheStats(app)
            _uiState.update {
                it.copy(
                    cachedTrackKeys = cachedKeys,
                    cacheStats = stats,
                    bannerMessage = "已移除离线缓存：${track.title}"
                )
            }
        }
    }

    // ==================== Playback Controls ====================

    /** A song row can be a shortcut to the current session, even from another list. */
    fun resumeIfCurrent(track: Track): Boolean {
        val state = _uiState.value
        if (state.currentTrack?.stableKey != track.stableKey) return false
        val controller = mediaController ?: return true
        if (state.originalOffer != null || controller.isPlaying) return true
        when {
            state.playbackError != null -> retryCurrentTrack()
            controller.playbackState == Player.STATE_ENDED -> {
                if (transcodeSeekOffsetMs > 0L) {
                    seekTo(0L)
                } else {
                    controller.seekTo(0L)
                    controller.play()
                }
            }
            !controller.playWhenReady -> togglePlayPause()
            // A stream being prepared, buffered or waiting for audio focus will resume on its own.
        }
        return true
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val newQueue = queueEngine.setQueue(
            tracks = tracks,
            startIndex = startIndex,
            mode = _uiState.value.queueState.mode
        )
        applyQueueChange(newQueue, startPositionMs = 0L, playWhenReady = true)
    }

    fun startShuffleRadio(pool: List<Track>) {
        if (pool.isEmpty()) {
            _uiState.update { it.copy(bannerMessage = "暂无曲目，请先扫描本地或添加远程曲库") }
            return
        }
        val startIdx = kotlin.random.Random.nextInt(pool.size)
        val newQueue = queueEngine.setQueue(
            tracks = pool,
            startIndex = startIdx,
            mode = PlaybackMode.SHUFFLE
        )
        applyQueueChange(newQueue, startPositionMs = 0L, playWhenReady = true)
    }

    fun playQueueIndex(index: Int) {
        val current = _uiState.value.queueState
        if (index !in current.tracks.indices) return
        val updated = queueEngine.playAt(current, index)
        applyQueueChange(updated, startPositionMs = 0L, playWhenReady = true)
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (_uiState.value.playbackError != null) {
            retryCurrentTrack()
            return
        }
        if (controller.isPlaying) {
            controller.pause()
            persistPlaybackContextAsync()
        } else {
            if (controller.mediaItemCount == 0 && !_uiState.value.queueState.isEmpty) {
                syncQueueToController(
                    queue = _uiState.value.queueState,
                    startPositionMs = _playbackProgress.value.positionMs,
                    playWhenReady = true
                )
            } else {
                if (controller.playbackState == Player.STATE_IDLE || controller.playbackState == Player.STATE_ENDED) {
                    if (controller.playbackState == Player.STATE_ENDED && transcodeSeekOffsetMs > 0L) {
                        seekTo(0L)
                        PlaybackServiceBridge.requestNotificationRefresh()
                        return
                    }
                    controller.prepare()
                    if (controller.playbackState == Player.STATE_ENDED) {
                        controller.seekTo(0L)
                    }
                }
                controller.play()
                PlaybackServiceBridge.requestNotificationRefresh()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val state = _uiState.value
        val track = state.currentTrack
        val dur = _playbackProgress.value.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
        val clamped = positionMs.coerceAtLeast(0L).let { if (dur > 0L) it.coerceAtMost(dur) else it }
        val controller = mediaController

        if (controller != null && track != null && controller.mediaItemCount > 0 &&
            isUncachedNavidromeTranscode(track, state) &&
            (!controller.isCurrentMediaItemSeekable || transcodeSeekOffsetMs > 0L)
        ) {
            val targetSec = (clamped / 1000L).toInt().coerceAtLeast(0)
            val newOffsetMs = targetSec * 1000L
            val onWifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
            val completeCacheMap = AudioCacheHolder.getCachedCompleteKeyMap()
            val offsetItem = buildMediaItem(
                track = track,
                servers = state.remoteServers,
                isOnWifi = onWifi,
                completeCacheMap = completeCacheMap,
                timeOffsetSeconds = targetSec
            )
            val curIdx = controller.currentMediaItemIndex
            val shouldPlay = controller.playWhenReady || controller.isPlaying || controller.playbackState == Player.STATE_ENDED
            isInternalMediaSync = true
            try {
                transcodeSeekOffsetMs = newOffsetMs
                controller.replaceMediaItem(curIdx, offsetItem)
                controller.seekTo(curIdx, 0L)
                controller.playWhenReady = shouldPlay
                controller.prepare()
            } finally {
                isInternalMediaSync = false
            }
            _playbackProgress.update { it.copy(positionMs = newOffsetMs, durationMs = dur) }
            lastSavedPosMs = newOffsetMs
            persistPlaybackContextAsync()
            return
        }

        transcodeSeekOffsetMs = 0L
        controller?.seekTo(clamped)
        _playbackProgress.update { it.copy(positionMs = clamped) }
        lastSavedPosMs = clamped
        persistPlaybackContextAsync()
    }

    fun skipNext() {
        val res = queueEngine.next(_uiState.value.queueState, userInitiated = true)
        if (res.reachedEnd) {
            mediaController?.pause()
            return
        }
        applyQueueChange(res.state, startPositionMs = 0L, playWhenReady = true)
    }

    fun skipPrevious() {
        val pos = currentEffectivePositionMs()
        val res = queueEngine.previous(_uiState.value.queueState, currentPositionMs = pos)
        if (res.shouldRestartCurrent) {
            seekTo(0L)
            mediaController?.play()
        } else {
            applyQueueChange(res.state, startPositionMs = 0L, playWhenReady = true)
        }
    }

    fun cyclePlaybackMode() {
        val updated = queueEngine.cycleMode(_uiState.value.queueState)
        val modeLabel = when (updated.mode) {
            PlaybackMode.SEQUENTIAL -> "顺序播放"
            PlaybackMode.REPEAT_ALL -> "列表循环"
            PlaybackMode.REPEAT_ONE -> "单曲循环"
            PlaybackMode.SHUFFLE -> "随机播放"
        }
        _uiState.update { it.copy(queueState = updated, bannerMessage = modeLabel) }
        updateControllerQueuePreservingCurrent(updated)
        persistPlaybackContextAsync()
    }

    fun enqueueNext(track: Track) {
        val current = _uiState.value.queueState
        val updated = queueEngine.enqueueNext(current, track)
        _uiState.update { it.copy(queueState = updated, bannerMessage = "已添加到下一首播放：${track.title}") }
        if (current.isEmpty) {
            syncQueueToController(updated, startPositionMs = 0L, playWhenReady = true)
        } else {
            updateControllerQueuePreservingCurrent(updated)
        }
        persistPlaybackContextAsync()
    }

    fun moveQueueTrack(fromIndex: Int, toIndex: Int) {
        val current = _uiState.value.queueState
        val updated = queueEngine.moveTrack(current, fromIndex, toIndex)
        if (updated == current) return
        _uiState.update { it.copy(queueState = updated) }
        updateControllerQueuePreservingCurrent(updated)
        persistPlaybackContextAsync()
    }

    fun removeQueueTrackAt(index: Int) {
        val current = _uiState.value.queueState
        val removingCurrent = index == current.currentIndex
        val updated = queueEngine.removeAt(current, index)
        val controller = mediaController
        val wasPlaying = controller?.isPlaying == true

        _playbackProgress.update {
            it.copy(
                positionMs = if (updated.isEmpty || removingCurrent) 0L else it.positionMs,
                durationMs = updated.currentTrack?.durationMs ?: 0L
            )
        }
        _uiState.update {
            it.copy(
                queueState = updated,
                playbackError = null
            )
        }
        if (updated.isEmpty) {
            transcodeSeekOffsetMs = 0L
            isInternalMediaSync = true
            controller?.stop()
            controller?.clearMediaItems()
            isInternalMediaSync = false
            _uiState.update { it.copy(isPlaying = false, isBuffering = false, currentLyrics = ParsedLyrics()) }
        } else if (removingCurrent) {
            transcodeSeekOffsetMs = 0L
            syncQueueToController(updated, startPositionMs = 0L, playWhenReady = wasPlaying)
            updated.currentTrack?.let { loadLyricsFor(it) }
        } else {
            updateControllerQueuePreservingCurrent(updated)
        }
        persistPlaybackContextAsync()
    }

    fun retryCurrentTrack() {
        val queue = _uiState.value.queueState
        if (queue.isEmpty) return
        _uiState.update { it.copy(playbackError = null) }
        syncQueueToController(queue, startPositionMs = _playbackProgress.value.positionMs, playWhenReady = true)
    }

    fun dismissOriginal(offer: OriginalQualityOffer) {
        PlaybackServiceBridge.streamRecovery.dismiss(offer)
    }

    fun playOriginalOnce(offer: OriginalQualityOffer) {
        if (_uiState.value.originalOffer !== offer) return
        if (PlaybackServiceBridge.streamRecovery.accept(offer)) {
            transcodeSeekOffsetMs = 0L
            _uiState.update { it.copy(playbackError = null) }
        }
    }

    /**
     * Permanently switches the current network policy of the active remote server to original quality,
     * avoiding repeated prompts on servers without server-side transcoding (e.g. Navidrome without FFmpeg).
     */
    fun useOriginalQualityAlways(offer: OriginalQualityOffer) {
        val state = _uiState.value
        if (state.originalOffer !== offer) return
        val track = state.currentTrack ?: return
        val server = state.remoteServers.firstOrNull { it.id == track.remoteServerId } ?: return
        val onWifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
        val updated = if (onWifi) {
            server.copy(
                playbackOverride = null,
                wifiPolicy = CellularBitratePolicy.RAW_LOSSLESS,
                wifiRawLossless = true
            )
        } else {
            server.copy(
                playbackOverride = null,
                cellularPolicy = CellularBitratePolicy.RAW_LOSSLESS
            )
        }
        val servers = state.remoteServers.map { if (it.id == updated.id) updated else it }
        PlaybackServiceBridge.streamRecovery.dismiss(offer)
        val label = if (onWifi) "Wi-Fi 已设为原始音质" else "移动网络已设为原始音质"
        _uiState.update {
            it.copy(
                remoteServers = servers,
                isOnWifi = onWifi,
                playbackError = null,
                bannerMessage = label
            )
        }
        viewModelScope.launch { mutateAndSaveLightState { it.copy(remoteServers = servers) } }
        val pos = currentEffectivePositionMs()
        syncQueueToController(state.queueState, startPositionMs = pos, playWhenReady = true)
    }

    /** Stream quality belongs to the playing server. Keep different libraries independent. */
    fun setPlaybackQuality(overrideKbps: Int?, wifiKbps: Int, cellularKbps: Int) {
        val state = _uiState.value
        val track = state.currentTrack ?: return
        if (track.sourceType != TrackSourceType.NAVIDROME_SUBSONIC || track.stableKey in state.cachedTrackKeys) return
        val server = state.remoteServers.firstOrNull { it.id == track.remoteServerId } ?: return
        fun policy(rate: Int) = CellularBitratePolicy.entries.find { it.bitrateKbps == rate }
        val updated = server.copy(
            playbackOverride = if (overrideKbps == null) null else policy(overrideKbps) ?: return,
            wifiPolicy = policy(wifiKbps) ?: return,
            wifiRawLossless = wifiKbps == 0,
            cellularPolicy = policy(cellularKbps) ?: return
        )
        if (updated == server && !state.usingOriginalOnce && state.playbackError == null) return
        val servers = state.remoteServers.map { if (it.id == updated.id) updated else it }
        val wifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
        val resumePosMs = currentEffectivePositionMs()
        _uiState.update { it.copy(remoteServers = servers, isOnWifi = wifi) }
        viewModelScope.launch { mutateAndSaveLightState { it.copy(remoteServers = servers) } }
        if (state.usingOriginalOnce || state.playbackError != null ||
            server.streamPolicy(state.isOnWifi) != updated.streamPolicy(wifi)
        ) {
            mediaController?.let { controller ->
                _uiState.update { it.copy(playbackError = null) }
                syncQueueToController(state.queueState, resumePosMs, controller.playWhenReady || state.playbackError != null)
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackParameters(PlaybackParameters(clamped))
        _uiState.update { it.copy(playbackSpeed = clamped) }
        persistPlaybackContextAsync()
    }

    // ==================== Favorites & Playlists (Persist-First) ====================

    fun toggleFavorite(track: Track) {
        lastLocalFavoriteEditAtMs = System.currentTimeMillis()
        var added = false
        var nextFavs: Set<String> = emptySet()
        _uiState.update { cur ->
            val mutable = cur.favoriteKeys.toMutableSet()
            added = if (track.stableKey in mutable) {
                mutable.remove(track.stableKey)
                false
            } else {
                mutable.add(track.stableKey)
                true
            }
            nextFavs = mutable
            val updatedFavTracks = cur.allTracks.filter { it.stableKey in mutable }
            cur.copy(
                favoriteKeys = mutable,
                favoriteTracks = updatedFavTracks,
                bannerMessage = if (added) "已收藏：${track.title}" else "已取消收藏"
            )
        }
        viewModelScope.launch {
            mutateAndSaveLightState { it.copy(favoriteKeys = nextFavs) }
            if (track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC) {
                RemoteLibraryClient.syncFavoriteToServer(track, added, _uiState.value.remoteServers)
            }
        }
    }

    fun createPlaylist(rawName: String) {
        val name = rawName.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val newPlaylist = UserPlaylist(
                id = "pl_${UUID.randomUUID().toString().take(8)}",
                name = name,
                trackKeys = emptyList(),
                sourceFormat = "CUSTOM",
                createdAtMs = now,
                updatedAtMs = now
            )
            val updatedList = listOf(newPlaylist) + _uiState.value.playlists
            mutateAndSaveLightState { it.copy(playlists = updatedList) }
            _uiState.update { it.copy(playlists = updatedList, bannerMessage = "已创建歌单：$name") }
        }
    }

    fun createPlaylistWithTrack(rawName: String, initialTrack: Track) {
        val name = rawName.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val newPlaylist = UserPlaylist(
                id = "pl_${UUID.randomUUID().toString().take(8)}",
                name = name,
                trackKeys = listOf(initialTrack.stableKey),
                importedTracks = listOf(initialTrack),
                sourceFormat = "CUSTOM",
                createdAtMs = now,
                updatedAtMs = now
            )
            val updatedList = listOf(newPlaylist) + _uiState.value.playlists
            mutateAndSaveLightState { it.copy(playlists = updatedList) }
            _uiState.update { it.copy(playlists = updatedList, bannerMessage = "已创建「$name」并加入曲目") }
        }
    }

    fun renamePlaylist(playlistId: String, rawNewName: String) {
        val newName = rawNewName.trim()
        if (newName.isEmpty()) return
        viewModelScope.launch {
            val updatedList = _uiState.value.playlists.map { pl ->
                if (pl.id == playlistId) pl.copy(name = newName, updatedAtMs = System.currentTimeMillis()) else pl
            }
            mutateAndSaveLightState { it.copy(playlists = updatedList) }
            _uiState.update { it.copy(playlists = updatedList, bannerMessage = "歌单已重命名为：$newName") }
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            val updatedList = _uiState.value.playlists.filterNot { it.id == playlistId }
            mutateAndSaveLightState { it.copy(playlists = updatedList) }
            rebuildCombinedLibrary(newPlaylists = updatedList, message = "已删除歌单")
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        viewModelScope.launch {
            val updatedList = _uiState.value.playlists.map { pl ->
                if (pl.id != playlistId) {
                    pl
                } else {
                    val keys = if (track.stableKey in pl.trackKeys) pl.trackKeys else pl.trackKeys + track.stableKey
                    val extraImported = if (pl.importedTracks.any { it.stableKey == track.stableKey }) {
                        pl.importedTracks
                    } else {
                        pl.importedTracks + track
                    }
                    pl.copy(trackKeys = keys, importedTracks = extraImported, updatedAtMs = System.currentTimeMillis())
                }
            }
            mutateAndSaveLightState { it.copy(playlists = updatedList) }
            _uiState.update { it.copy(playlists = updatedList, bannerMessage = "已加入歌单") }
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackKey: String) {
        viewModelScope.launch {
            val updatedList = _uiState.value.playlists.map { pl ->
                if (pl.id != playlistId) {
                    pl
                } else {
                    pl.copy(
                        trackKeys = pl.trackKeys.filterNot { it == trackKey },
                        importedTracks = pl.importedTracks.filterNot { it.stableKey == trackKey },
                        updatedAtMs = System.currentTimeMillis()
                    )
                }
            }
            mutateAndSaveLightState { it.copy(playlists = updatedList) }
            rebuildCombinedLibrary(newPlaylists = updatedList, message = "已从歌单移除")
        }
    }

    fun importPlaylistFromText(rawContent: String, fallbackName: String = "外部导入歌单") {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) {
                PlaylistParser.parseAuto(rawContent, fallbackName.ifBlank { "外部导入歌单" })
            }
            if (parsed.tracks.isEmpty()) {
                _uiState.update { it.copy(bannerMessage = "未解析到有效音频地址，请检查 M3U/JSON 或直链格式") }
                return@launch
            }
            val now = System.currentTimeMillis()
            val newPl = UserPlaylist(
                id = "imp_${UUID.randomUUID().toString().take(8)}",
                name = parsed.name,
                trackKeys = parsed.tracks.map { it.stableKey },
                importedTracks = parsed.tracks,
                sourceFormat = parsed.format,
                createdAtMs = now,
                updatedAtMs = now
            )
            val updatedList = listOf(newPl) + _uiState.value.playlists
            mutateAndSaveLightState { it.copy(playlists = updatedList) }
            rebuildCombinedLibrary(
                newPlaylists = updatedList,
                message = "已导入「${parsed.name}」（${parsed.tracks.size} 首）"
            )
        }
    }

    fun importPlaylistFromUri(uri: Uri) {
        viewModelScope.launch {
            val (content, displayName) = withContext(Dispatchers.IO) {
                val text = runCatching {
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        LrcParser.decodeBytes(stream.readBytes())
                    }
                }.getOrNull().orEmpty()
                val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
                    ?.ifBlank { "文件歌单" } ?: "文件歌单"
                text to name
            }
            importPlaylistFromText(content, displayName)
        }
    }

    fun resolvePlaylistTracks(playlist: UserPlaylist): List<Track> {
        val state = _uiState.value
        val byKey = state.trackByKey
        val importedMap = if (playlist.importedTracks.isEmpty()) emptyMap()
        else playlist.importedTracks.associateBy { it.stableKey }
        val fromKeys = playlist.trackKeys.mapNotNull { byKey[it] ?: importedMap[it] }
        return if (fromKeys.isNotEmpty()) {
            TrackLibraryEngine.deduplicate(fromKeys)
        } else {
            TrackLibraryEngine.deduplicate(playlist.importedTracks)
        }
    }

    fun resolvePlaylistArtwork(playlist: UserPlaylist): String? {
        val byKey = _uiState.value.trackByKey
        playlist.trackKeys.firstNotNullOfOrNull { key ->
            byKey[key]?.artworkUri?.takeIf { it.isNotBlank() }
        }?.let { return it }
        return playlist.importedTracks.firstNotNullOfOrNull { it.artworkUri?.takeIf { uri -> uri.isNotBlank() } }
    }

    // ==================== Local Library Scan & Filters ====================

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasLocalPermission = granted) }
        if (granted) {
            scanLocalLibrary(showFeedback = true)
        } else {
            _uiState.update { it.copy(bannerMessage = "未授予本地音频权限") }
        }
    }

    fun scanLocalLibrary(showFeedback: Boolean = true) {
        scanJob?.cancel()
        val token = scanGuard.nextToken()
        val hasPerm = LocalMusicScanner.hasAudioPermission(app)
        _uiState.update { it.copy(hasLocalPermission = hasPerm, isScanningLocal = true) }

        scanJob = viewModelScope.launch {
            try {
                val state = _uiState.value
                val result = LocalMusicScanner.scanLocalAudio(
                    context = app,
                    minDurationMs = state.localMinDurationMs,
                    excludedFolders = state.excludedFolders
                )
                if (!scanGuard.isCurrent(token)) return@launch

                val msg = when {
                    result.permissionMissing -> if (showFeedback) "请先授予本地音频访问权限" else null
                    showFeedback -> "扫描完成：共发现 ${result.tracks.size} 首本地曲目"
                    else -> null
                }

                rebuildCombinedLibrary(
                    newLocalTracks = result.tracks,
                    newDiscoveredFolders = result.allDiscoveredFolders,
                    newHasPermission = !result.permissionMissing,
                    message = msg
                )
            } catch (_: Throwable) {
                if (scanGuard.isCurrent(token) && showFeedback) {
                    _uiState.update { it.copy(bannerMessage = "本地扫描遇到异常，请稍后重试") }
                }
            } finally {
                if (scanGuard.isCurrent(token)) {
                    _uiState.update { it.copy(isScanningLocal = false) }
                }
            }
        }
    }

    fun updateLocalMinDuration(minDurationMs: Long) {
        viewModelScope.launch {
            val safeMs = minDurationMs.coerceAtLeast(0L)
            mutateAndSaveLightState { it.copy(localMinDurationMs = safeMs) }
            _uiState.update { it.copy(localMinDurationMs = safeMs) }
            scanLocalLibrary(showFeedback = false)
        }
    }

    fun toggleExcludedFolder(folderName: String) {
        viewModelScope.launch {
            val nextSet = _uiState.value.excludedFolders.toMutableSet()
            if (folderName in nextSet) nextSet.remove(folderName) else nextSet.add(folderName)
            mutateAndSaveLightState { it.copy(excludedFolders = nextSet) }
            _uiState.update { it.copy(excludedFolders = nextSet) }
            scanLocalLibrary(showFeedback = false)
        }
    }

    // ==================== Multi-Field Search ====================

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        val snapshot = _uiState.value.allTracks
        searchRunner.submit(
            onLoadingChanged = { loading -> _uiState.update { it.copy(isSearching = loading) } },
            block = {
                withContext(Dispatchers.Default) {
                    if (query.isNotBlank()) delay(45L)
                    TrackLibraryEngine.search(snapshot, query)
                }
            },
            onSuccess = { results -> _uiState.update { it.copy(searchResults = results) } },
            onError = { _uiState.update { it.copy(searchResults = snapshot) } }
        )
    }

    // ==================== Lyrics (Custom -> Local/Embedded -> Navidrome/WebDAV) ====================

    private fun loadLyricsFor(track: Track) {
        lyricJob?.cancel()
        val token = lyricGuard.nextToken()
        _uiState.update { it.copy(isLoadingLyrics = true, currentLyrics = ParsedLyrics()) }

        lyricJob = viewModelScope.launch {
            try {
                var parsed = LocalMusicScanner.loadLyricsForTrack(
                    context = app,
                    track = track,
                    customLyricsByTrackKey = persistedCache.customLyricsByTrackKey
                )
                if (parsed.isEmpty && track.isRemoteStream) {
                    parsed = RemoteLibraryClient.fetchRemoteLyrics(track, _uiState.value.remoteServers)
                }
                if (lyricGuard.isCurrent(token)) {
                    _uiState.update { it.copy(currentLyrics = parsed) }
                }
            } catch (_: Throwable) {
                if (lyricGuard.isCurrent(token)) {
                    _uiState.update { it.copy(currentLyrics = ParsedLyrics()) }
                }
            } finally {
                if (lyricGuard.isCurrent(token)) {
                    _uiState.update { it.copy(isLoadingLyrics = false) }
                }
            }
        }
    }

    fun importLyricsFileForCurrentTrack(uri: Uri) {
        val current = _uiState.value.currentTrack ?: return
        viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        LrcParser.decodeBytes(stream.readBytes())
                    }
                }.getOrNull().orEmpty()
            }
            val parsed = LrcParser.parse(decoded)
            if (parsed.isEmpty) {
                _uiState.update { it.copy(bannerMessage = "未检测到有效时间轴 LRC 歌词") }
                return@launch
            }
            val updatedMap = persistedCache.customLyricsByTrackKey + (current.stableKey to decoded)
            mutateAndSaveLightState { it.copy(customLyricsByTrackKey = updatedMap) }
            _uiState.update { it.copy(currentLyrics = parsed, bannerMessage = "已绑定歌词（共 ${parsed.lines.size} 句）") }
        }
    }

    // ==================== Equalizer, BassBoost, Stereo Balance, Sleep Timer & Cache ====================

    fun setEqualizerEnabled(enabled: Boolean) {
        HardwareEqualizerManager.setEnabled(enabled)
        persistAudioFxState(debounced = false)
    }

    fun selectEqualizerPreset(presetIndex: Int) {
        HardwareEqualizerManager.selectPreset(presetIndex)
        persistAudioFxState(debounced = false)
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        HardwareEqualizerManager.setBandLevel(bandIndex, levelMb)
        persistAudioFxState(debounced = true)
    }

    fun setBassBoostEnabled(enabled: Boolean) {
        HardwareEqualizerManager.setBassBoostEnabled(enabled)
        persistAudioFxState(debounced = false)
    }

    fun setBassBoostStrength(strength: Int) {
        HardwareEqualizerManager.setBassBoostStrength(strength)
        persistAudioFxState(debounced = true)
    }

    fun setStereoBalance(balance: Float) {
        PlaybackServiceBridge.setStereoBalance(balance)
        persistAudioFxState(debounced = true)
    }

    private fun persistAudioFxState(debounced: Boolean) {
        eqSaveJob?.cancel()
        eqSaveJob = viewModelScope.launch {
            if (debounced) delay(280L)
            val eq = HardwareEqualizerManager.state.value
            val balance = PlaybackServiceBridge.stereoBalanceValue
            mutateAndSaveLightState {
                it.copy(
                    eqEnabled = eq.enabled,
                    eqPresetIndex = eq.selectedPresetIndex,
                    eqBandLevelsMb = eq.bands.map { b -> b.levelMb },
                    bassBoostEnabled = eq.bassBoostEnabled,
                    bassBoostStrength = eq.bassBoostStrength,
                    stereoBalance = balance
                )
            }
        }
    }

    fun setSleepTimer(mode: SleepTimerMode, minutes: Int = 0) {
        PlaybackServiceBridge.requestSleepTimer(mode, minutes)
        val msg = when (mode) {
            SleepTimerMode.OFF -> "已关闭睡眠定时"
            SleepTimerMode.STOP_AFTER_TRACK -> "已设定：播完当前曲目后停止"
            SleepTimerMode.COUNTDOWN -> "已设定：${minutes} 分钟后停止播放"
        }
        _uiState.update { it.copy(bannerMessage = msg) }
    }

    fun refreshCacheStats() {
        viewModelScope.launch {
            val stats = AudioCacheHolder.computeCacheStats(app)
            val cachedKeys = withContext(Dispatchers.IO) {
                AudioCacheHolder.findCachedTrackKeys(
                    app,
                    _uiState.value.allTracks,
                    persistedCache.explicitOfflineTrackKeys
                )
            }
            _uiState.update { it.copy(cacheStats = stats, cachedTrackKeys = cachedKeys) }
        }
    }

    fun clearCoverCache() {
        if (_uiState.value.isClearingCache) return
        viewModelScope.launch {
            _uiState.update { it.copy(isClearingCache = true) }
            try {
                val stats = AudioCacheHolder.clearCoverCache(app)
                _uiState.update { it.copy(cacheStats = stats, bannerMessage = "已清理封面缓存，离线歌曲已保留") }
            } finally {
                _uiState.update { it.copy(isClearingCache = false) }
            }
        }
    }

    fun clearAllCaches() {
        if (_uiState.value.isClearingCache || _uiState.value.preCacheProgress.active) return
        viewModelScope.launch {
            _uiState.update { it.copy(isClearingCache = true) }
            try {
                val updatedStats = AudioCacheHolder.clearAllCaches(app)
                mutateAndSaveLightState { it.copy(explicitOfflineTrackKeys = emptySet()) }
                _uiState.update {
                    it.copy(
                        cacheStats = updatedStats,
                        cachedTrackKeys = emptySet(),
                        bannerMessage = "已清理音频与封面缓存"
                    )
                }
            } finally {
                _uiState.update { it.copy(isClearingCache = false) }
            }
        }
    }

    fun consumeBannerMessage() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    fun submitFeedback(
        category: FeedbackCategory,
        title: String,
        detail: String,
        contact: String,
        includeDeviceContext: Boolean,
        onResult: (FeedbackSubmitResult) -> Unit
    ) {
        if (_uiState.value.isSubmittingFeedback) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingFeedback = true) }
            try {
                val result = FeedbackClient.submit(
                    category = category,
                    title = title,
                    detail = detail,
                    contact = contact,
                    includeDeviceContext = includeDeviceContext,
                    currentTrack = _uiState.value.currentTrack
                )
                _uiState.update { it.copy(bannerMessage = result.message) }
                onResult(result)
            } finally {
                _uiState.update { it.copy(isSubmittingFeedback = false) }
            }
        }
    }

    // ==================== Built-in Cloud Library & Self-Registration ====================

    fun refreshCloudPortalConfig(silent: Boolean = true) {
        if (_uiState.value.isLoadingCloudConfig) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCloudConfig = true) }
            try {
                val fetched = PortalClient.fetchClientConfig()
                val cfg = fetched.config
                if (fetched.ok && cfg != null) {
                    val (updatedServers, migrated) = PortalProtocol.applyManagedCloudUrl(
                        servers = _uiState.value.remoteServers,
                        config = cfg
                    )
                    if (migrated) {
                        RemoteAuthRegistry.updateServers(updatedServers)
                        mutateAndSaveLightState {
                            it.copy(cloudPortalConfig = cfg, remoteServers = updatedServers)
                        }
                        _uiState.update {
                            it.copy(cloudPortalConfig = cfg, remoteServers = updatedServers)
                        }
                        val managedId = updatedServers.firstOrNull {
                            it.enabled && (it.isManagedCloud || it.id == PortalProtocol.BUILTIN_CLOUD_SERVER_ID)
                        }?.id
                        if (managedId != null) {
                            syncRemoteServer(managedId)
                        }
                    } else {
                        mutateAndSaveLightState { it.copy(cloudPortalConfig = cfg) }
                        _uiState.update { it.copy(cloudPortalConfig = cfg) }
                    }
                } else if (!silent && fetched.message.isNotBlank()) {
                    _uiState.update { it.copy(bannerMessage = fetched.message) }
                }
            } finally {
                _uiState.update { it.copy(isLoadingCloudConfig = false) }
            }
        }
    }

    fun loginBuiltInCloud(
        rawUsername: String,
        password: String,
        onResult: (ok: Boolean, message: String) -> Unit
    ) {
        val username = rawUsername.trim()
        if (username.isEmpty() || password.isEmpty()) {
            onResult(false, "请输入用户名和密码")
            return
        }
        if (_uiState.value.isAuthenticatingCloud) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthenticatingCloud = true) }
            try {
                var cfg = _uiState.value.cloudPortalConfig
                if (!cfg.hasLibraryEndpoint) {
                    val fetched = PortalClient.fetchClientConfig()
                    if (fetched.ok && fetched.config != null) {
                        cfg = fetched.config
                        mutateAndSaveLightState { it.copy(cloudPortalConfig = cfg) }
                        _uiState.update { it.copy(cloudPortalConfig = cfg) }
                    }
                }
                if (!cfg.hasLibraryEndpoint) {
                    onResult(false, "服务端暂未下发云曲库地址，请联系服主配置 LIBRARY_BASE_URL 或手动添加服务器")
                    return@launch
                }

                val existing = _uiState.value.managedCloudServer
                val switchedAccount = existing != null && !existing.username.equals(username, ignoreCase = true)
                val candidate = (existing ?: RemoteServerConfig(
                    id = PortalProtocol.BUILTIN_CLOUD_SERVER_ID,
                    name = cfg.libraryName,
                    type = RemoteServerType.NAVIDROME_SUBSONIC,
                    baseUrl = cfg.libraryBaseUrl,
                    isManagedCloud = true
                )).copy(
                    id = existing?.id ?: PortalProtocol.BUILTIN_CLOUD_SERVER_ID,
                    name = cfg.libraryName,
                    type = RemoteServerType.NAVIDROME_SUBSONIC,
                    baseUrl = cfg.libraryBaseUrl,
                    username = username,
                    password = password,
                    enabled = true,
                    isManagedCloud = true
                )

                val test = RemoteLibraryClient.testConnection(candidate)
                if (!test.ok) {
                    onResult(false, test.detail)
                    return@launch
                }

                if (switchedAccount) {
                    val curState = _uiState.value
                    val cleanedFavs = TrackLibraryEngine.removeServerFavorites(
                        currentFavorites = curState.favoriteKeys,
                        serverId = candidate.id,
                        serverTracks = curState.remoteTracks
                    )
                    mutateAndSaveLightState { it.copy(favoriteKeys = cleanedFavs) }
                    _uiState.update { it.copy(favoriteKeys = cleanedFavs) }
                }

                _uiState.update { it.copy(serverStatuses = it.serverStatuses + (candidate.id to test)) }
                saveRemoteServer(
                    config = candidate,
                    autoSync = true,
                    customBannerMessage = "已登录${candidate.name}，正在同步曲库"
                )
                onResult(true, "登录成功，正在同步曲库")
            } finally {
                _uiState.update { it.copy(isAuthenticatingCloud = false) }
            }
        }
    }

    fun registerBuiltInCloud(
        rawUsername: String,
        password: String,
        confirmPassword: String,
        rawInviteCode: String,
        onResult: (ok: Boolean, message: String) -> Unit
    ) {
        val currentCfg = _uiState.value.cloudPortalConfig
        val validationError = PortalProtocol.validateRegistrationInput(
            username = rawUsername,
            password = password,
            confirmPassword = confirmPassword,
            inviteCode = rawInviteCode,
            inviteCodeRequired = currentCfg.inviteCodeRequired
        )
        if (validationError != null) {
            onResult(false, validationError)
            return
        }
        if (_uiState.value.isAuthenticatingCloud) return

        viewModelScope.launch {
            _uiState.update { it.copy(isAuthenticatingCloud = true) }
            try {
                val reg = PortalClient.registerAccount(
                    username = rawUsername.trim(),
                    password = password,
                    inviteCode = rawInviteCode.trim()
                )
                if (!reg.ok) {
                    onResult(false, reg.message)
                    return@launch
                }

                var libUrl = reg.libraryBaseUrl.ifBlank { _uiState.value.cloudPortalConfig.libraryBaseUrl }
                var libName = reg.libraryName.ifBlank { _uiState.value.cloudPortalConfig.libraryName }
                if (libUrl.isBlank()) {
                    val fetched = PortalClient.fetchClientConfig()
                    if (fetched.ok && fetched.config != null) {
                        val nextCfg = fetched.config
                        mutateAndSaveLightState { it.copy(cloudPortalConfig = nextCfg) }
                        _uiState.update { it.copy(cloudPortalConfig = nextCfg) }
                        libUrl = nextCfg.libraryBaseUrl
                        libName = nextCfg.libraryName
                    }
                } else {
                    val nextCfg = _uiState.value.cloudPortalConfig.copy(
                        libraryBaseUrl = libUrl,
                        libraryName = libName
                    )
                    mutateAndSaveLightState { it.copy(cloudPortalConfig = nextCfg) }
                    _uiState.update { it.copy(cloudPortalConfig = nextCfg) }
                }

                if (libUrl.isBlank()) {
                    onResult(true, "账号注册成功，但服务端尚未配置曲库地址")
                    return@launch
                }

                val existing = _uiState.value.managedCloudServer
                val server = (existing ?: RemoteServerConfig(
                    id = PortalProtocol.BUILTIN_CLOUD_SERVER_ID,
                    name = libName,
                    type = RemoteServerType.NAVIDROME_SUBSONIC,
                    baseUrl = libUrl,
                    isManagedCloud = true
                )).copy(
                    id = existing?.id ?: PortalProtocol.BUILTIN_CLOUD_SERVER_ID,
                    name = libName,
                    type = RemoteServerType.NAVIDROME_SUBSONIC,
                    baseUrl = libUrl,
                    username = reg.username,
                    password = password,
                    enabled = true,
                    isManagedCloud = true
                )
                if (existing != null && !existing.username.equals(reg.username, ignoreCase = true)) {
                    val curState = _uiState.value
                    val cleanedFavs = TrackLibraryEngine.removeServerFavorites(
                        currentFavorites = curState.favoriteKeys,
                        serverId = server.id,
                        serverTracks = curState.remoteTracks
                    )
                    mutateAndSaveLightState { it.copy(favoriteKeys = cleanedFavs) }
                    _uiState.update { it.copy(favoriteKeys = cleanedFavs) }
                }
                saveRemoteServer(
                    config = server,
                    autoSync = true,
                    customBannerMessage = "注册成功，正在同步${server.name}"
                )
                onResult(true, reg.message)
            } finally {
                _uiState.update { it.copy(isAuthenticatingCloud = false) }
            }
        }
    }

    // ==================== In-App Update Push & Verified Self-Upgrade ====================

    fun checkForAppUpdate(manual: Boolean) {
        if (_uiState.value.appUpdate.isChecking) return
        viewModelScope.launch {
            _uiState.update { it.copy(appUpdate = it.appUpdate.copy(isChecking = true, errorMessage = null)) }
            try {
                val res = PortalClient.checkLatestRelease()
                val now = System.currentTimeMillis()
                if (!res.ok) {
                    if (manual) {
                        _uiState.update { it.copy(bannerMessage = res.message) }
                    }
                    return@launch
                }
                mutateAndSaveLightState { it.copy(lastUpdateCheckMs = now) }
                val release = res.release
                val hasUpdate = PortalProtocol.isUpdateAvailable(release, BuildConfig.VERSION_CODE)
                if (!hasUpdate) {
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(availableRelease = null, showPrompt = false),
                            bannerMessage = if (manual) "当前已是最新版本（v${BuildConfig.VERSION_NAME}）" else it.bannerMessage
                        )
                    }
                    return@launch
                }

                val shouldShow = PortalProtocol.shouldPromptUpdate(
                    release = release,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    skippedVersionCode = persistedCache.skippedUpdateVersionCode,
                    manualCheck = manual,
                    dismissedInSessionVersionCode = dismissedUpdateVersionCodeInSession
                )
                _uiState.update {
                    val prev = it.appUpdate.availableRelease
                    val releaseChanged = prev == null ||
                        prev.versionCode != release?.versionCode ||
                        prev.sha256 != release.sha256
                    it.copy(
                        appUpdate = it.appUpdate.copy(
                            availableRelease = release,
                            showPrompt = shouldShow || it.appUpdate.showPrompt,
                            readyApkPath = if (releaseChanged) null else it.appUpdate.readyApkPath,
                            pendingAutoInstallPath = if (releaseChanged) null else it.appUpdate.pendingAutoInstallPath,
                            errorMessage = null
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(appUpdate = it.appUpdate.copy(isChecking = false)) }
            }
        }
    }

    fun openUpdatePrompt() {
        checkForAppUpdate(manual = true)
    }

    fun consumePendingAutoInstall() {
        _uiState.update { it.copy(appUpdate = it.appUpdate.copy(pendingAutoInstallPath = null)) }
    }

    fun dismissUpdatePrompt() {
        if (_uiState.value.appUpdate.isDownloading) return
        val versionCode = _uiState.value.appUpdate.availableRelease?.versionCode ?: 0
        if (versionCode > dismissedUpdateVersionCodeInSession) {
            dismissedUpdateVersionCodeInSession = versionCode
        }
        _uiState.update { it.copy(appUpdate = it.appUpdate.copy(showPrompt = false, errorMessage = null)) }
    }

    fun skipAvailableUpdate() {
        val rel = _uiState.value.appUpdate.availableRelease ?: return
        if (rel.forceUpdate) return
        viewModelScope.launch {
            mutateAndSaveLightState { it.copy(skippedUpdateVersionCode = rel.versionCode) }
            _uiState.update { it.copy(appUpdate = it.appUpdate.copy(showPrompt = false, errorMessage = null)) }
        }
    }

    fun startUpdateDownload() {
        val release = _uiState.value.appUpdate.availableRelease ?: return
        if (_uiState.value.appUpdate.isDownloading) return
        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    appUpdate = it.appUpdate.copy(
                        isDownloading = true,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        readyApkPath = null,
                        errorMessage = null
                    )
                )
            }
            try {
                val result = PortalClient.downloadAndVerifyApk(
                    context = app,
                    release = release,
                    onProgress = { downloaded, total ->
                        _uiState.update {
                            it.copy(
                                appUpdate = it.appUpdate.copy(
                                    downloadedBytes = downloaded,
                                    totalBytes = total
                                )
                            )
                        }
                    }
                )
                if (result.ok && result.apkFile != null) {
                    val path = result.apkFile.absolutePath
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isDownloading = false,
                                readyApkPath = path,
                                pendingAutoInstallPath = path,
                                errorMessage = null
                            )
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isDownloading = false,
                                errorMessage = result.message.ifBlank { "下载失败，请稍后重试" }
                            )
                        )
                    }
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                _uiState.update {
                    it.copy(
                        appUpdate = it.appUpdate.copy(
                            isDownloading = false,
                            downloadedBytes = 0L,
                            totalBytes = 0L
                        )
                    )
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
    }

    // ==================== Internal Helpers ====================

    private fun repairTrackMetadata(track: Track): Track {
        val fixedTitle = MojibakeRepair.fixGbkMojibake(track.title)
        val fixedArtist = MojibakeRepair.fixGbkMojibake(track.artist)
        val fixedAlbum = MojibakeRepair.fixGbkMojibake(track.album)
        val fixedGenre = MojibakeRepair.fixGbkMojibake(track.genre)
        return if (fixedTitle == track.title && fixedArtist == track.artist &&
            fixedAlbum == track.album && fixedGenre == track.genre
        ) {
            track
        } else {
            track.copy(title = fixedTitle, artist = fixedArtist, album = fixedAlbum, genre = fixedGenre)
        }
    }

    private fun extractMediaItemTimeOffsetMs(item: MediaItem?): Long {
        val sec = item?.localConfiguration?.uri?.getQueryParameter("timeOffset")?.toLongOrNull() ?: 0L
        return (sec * 1000L).coerceAtLeast(0L)
    }

    private fun currentEffectivePositionMs(): Long {
        val controller = mediaController
        val fromController = if (controller != null && controller.mediaItemCount > 0) {
            transcodeSeekOffsetMs + controller.currentPosition.coerceAtLeast(0L)
        } else {
            0L
        }
        return fromController.takeIf { it > 0L } ?: _playbackProgress.value.positionMs.coerceAtLeast(0L)
    }

    private fun isUncachedNavidromeTranscode(track: Track, state: MusicUiState): Boolean {
        if (track.sourceType != TrackSourceType.NAVIDROME_SUBSONIC) return false
        if (track.stableKey in state.cachedTrackKeys) return false
        if (state.usingOriginalOnce) return false
        val server = state.remoteServers.firstOrNull { it.id == track.remoteServerId } ?: return false
        val onWifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
        return server.streamPolicy(onWifi) != CellularBitratePolicy.RAW_LOSSLESS
    }

    private suspend fun mutateAndSaveLightState(transform: (PersistedAppState) -> PersistedAppState) {
        val next = stateRepo.updateLightState(transform)
        persistedCache = next
    }

    private fun resolveOrBuildDailyPicks(
        merged: List<Track>,
        trackMap: Map<String, Track>,
        recentKeys: List<String>,
        favoriteKeys: Set<String>,
        playlists: List<UserPlaylist>,
        forceRefresh: Boolean
    ): List<Track> {
        if (merged.isEmpty()) {
            dailyPickKeys = emptyList()
            return emptyList()
        }
        val today = LocalDate.now().toEpochDay()
        val expectedCount = merged.size.coerceAtMost(3)
        if (!forceRefresh && dailyPickDaySeed == today && dailyPickKeys.isNotEmpty()) {
            val frozen = dailyPickKeys.mapNotNull { trackMap[it] }
            if (frozen.size >= expectedCount) {
                return frozen.take(expectedCount)
            }
        }
        val previousKeys = if (forceRefresh) dailyPickKeys.toSet() else emptySet()
        if (dailyPickDaySeed != today) {
            dailyPickDaySeed = today
            dailyBatchOffset = 0
        } else if (forceRefresh) {
            dailyBatchOffset++
        }
        val playlistTrackKeys = playlists.flatMapTo(HashSet()) { it.trackKeys }
        val picks = TrackLibraryEngine.dailyRecommendations(
            library = merged,
            recentKeys = recentKeys,
            daySeed = today,
            batchOffset = dailyBatchOffset,
            limit = 3,
            favoriteKeys = favoriteKeys,
            playlistTrackKeys = playlistTrackKeys,
            excludeKeys = previousKeys
        )
        dailyPickKeys = picks.map { it.stableKey }
        return picks
    }

    private suspend fun rebuildCombinedLibrary(
        newLocalTracks: List<Track> = _uiState.value.localTracks,
        newRemoteTracks: List<Track> = _uiState.value.remoteTracks,
        newPlaylists: List<UserPlaylist> = _uiState.value.playlists,
        newServers: List<RemoteServerConfig>? = null,
        newFavoriteKeys: Set<String>? = null,
        newDiscoveredFolders: List<String> = _uiState.value.allDiscoveredFolders,
        newHasPermission: Boolean = _uiState.value.hasLocalPermission,
        message: String? = null
    ) {
        val imported = newPlaylists.flatMap { it.importedTracks }
        val merged = withContext(Dispatchers.Default) {
            TrackLibraryEngine.deduplicate(newLocalTracks + newRemoteTracks + imported)
        }
        val (trackMap, albums, artists) = withContext(Dispatchers.Default) {
            Triple(
                merged.associateBy { it.stableKey },
                TrackLibraryEngine.groupAlbums(merged),
                TrackLibraryEngine.groupArtists(merged)
            )
        }
        val cachedKeys = withContext(Dispatchers.IO) {
            AudioCacheHolder.findCachedTrackKeys(app, merged, persistedCache.explicitOfflineTrackKeys)
        }
        val effectiveFavorites = newFavoriteKeys ?: _uiState.value.favoriteKeys
        val activeQuery = _uiState.value.searchQuery
        val (updatedDailyPicks, precomputedSearch) = withContext(Dispatchers.Default) {
            val picks = resolveOrBuildDailyPicks(
                merged = merged,
                trackMap = trackMap,
                recentKeys = _uiState.value.recentTrackKeys,
                favoriteKeys = effectiveFavorites,
                playlists = newPlaylists,
                forceRefresh = false
            )
            val search = if (activeQuery.isBlank()) merged else TrackLibraryEngine.search(merged, activeQuery)
            picks to search
        }
        _uiState.update { cur ->
            val favKeys = newFavoriteKeys ?: cur.favoriteKeys
            val refreshedSearch = when {
                cur.searchQuery == activeQuery -> precomputedSearch
                cur.searchQuery.isBlank() -> merged
                else -> cur.searchResults
            }
            val updatedFavs = merged.filter { it.stableKey in favKeys }
            val updatedRecents = cur.recentTrackKeys.mapNotNull { trackMap[it] }
            val updatedQueue = TrackLibraryEngine.refreshQueueMetadata(cur.queueState, trackMap)
            cur.copy(
                localTracks = newLocalTracks,
                remoteTracks = newRemoteTracks,
                importedTracks = imported,
                allTracks = merged,
                trackByKey = trackMap,
                albums = albums,
                artists = artists,
                favoriteKeys = favKeys,
                favoriteTracks = updatedFavs,
                recentTracks = updatedRecents,
                dailyPicks = updatedDailyPicks,
                playlists = newPlaylists,
                queueState = updatedQueue,
                // A quality change may have arrived while the cache was being scanned.
                remoteServers = newServers ?: cur.remoteServers,
                allDiscoveredFolders = newDiscoveredFolders,
                hasLocalPermission = newHasPermission,
                searchResults = refreshedSearch,
                cachedTrackKeys = cachedKeys,
                bannerMessage = message ?: cur.bannerMessage
            )
        }
    }

    private fun recordRecentTrack(track: Track) {
        _uiState.update { cur ->
            val updatedKeys = (listOf(track.stableKey) + cur.recentTrackKeys.filterNot { it == track.stableKey })
                .take(30)
            val updatedRecents = updatedKeys.mapNotNull { key ->
                cur.trackByKey[key] ?: if (key == track.stableKey) track else null
            }
            cur.copy(recentTrackKeys = updatedKeys, recentTracks = updatedRecents)
        }
    }

    private fun applyQueueChange(newQueue: QueueState, startPositionMs: Long, playWhenReady: Boolean) {
        val previousKey = _uiState.value.currentTrack?.stableKey
        newQueue.currentTrack?.let { recordRecentTrack(it) }
        _playbackProgress.update {
            it.copy(
                positionMs = startPositionMs,
                durationMs = newQueue.currentTrack?.durationMs ?: 0L
            )
        }
        _uiState.update {
            it.copy(
                queueState = newQueue,
                playbackError = null
            )
        }
        syncQueueToController(newQueue, startPositionMs, playWhenReady)
        val nextTrack = newQueue.currentTrack
        if (nextTrack != null && nextTrack.stableKey != previousKey) {
            loadLyricsFor(nextTrack)
        }
        persistPlaybackContextAsync()
    }

    private fun computeOrderedQueue(queue: QueueState): Pair<List<Track>, Int> {
        return if (queue.mode == PlaybackMode.SHUFFLE && queue.shuffleOrder.size == queue.tracks.size) {
            val ordered = queue.shuffleOrder.map { queue.tracks[it] }
            ordered to queue.shufflePosition.coerceIn(0, ordered.lastIndex)
        } else {
            queue.tracks to queue.currentIndex.coerceIn(0, queue.tracks.lastIndex)
        }
    }

    private fun buildMediaItem(
        track: Track,
        servers: List<RemoteServerConfig>,
        isOnWifi: Boolean,
        completeCacheMap: Map<String, String>,
        timeOffsetSeconds: Int = 0
    ): MediaItem {
        val spec = AudioCacheHolder.resolveStreamSpecFast(
            track = track,
            servers = servers,
            isOnWifi = isOnWifi,
            completeCacheKeyMap = completeCacheMap,
            timeOffsetSeconds = timeOffsetSeconds
        )
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setDisplayTitle(track.title)
            .setArtist(track.artist)
            .setSubtitle(track.artist)
            .setAlbumTitle(track.album)
            .setIsPlayable(true)
            .apply {
                if (!spec.isAlreadyCached && track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC &&
                    spec.cacheKey.startsWith("${track.stableKey}:mp3_")
                ) {
                    setExtras(Bundle().apply { putBoolean(ONLINE_TRANSCODE, true) })
                }
                track.artworkUri?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(track.stableKey)
            .setUri(Uri.parse(spec.uri))
            .setCustomCacheKey(spec.cacheKey)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun playerRepeatModeFor(mode: PlaybackMode): Int = when (mode) {
        PlaybackMode.SEQUENTIAL -> Player.REPEAT_MODE_OFF
        PlaybackMode.REPEAT_ALL, PlaybackMode.SHUFFLE -> Player.REPEAT_MODE_ALL
        PlaybackMode.REPEAT_ONE -> Player.REPEAT_MODE_ONE
    }

    /**
     * Updates queue order & repeat mode around the currently playing item WITHOUT calling
     * setMediaItems()/prepare(), preserving 100% glitch-free gapless playback.
     */
    private fun updateControllerQueuePreservingCurrent(queue: QueueState, refreshUrls: Boolean = false) {
        val controller = mediaController ?: return
        if (queue.isEmpty) return

        val currentKey = queue.currentTrack?.stableKey
        val activeMediaId = controller.currentMediaItem?.mediaId
        if (controller.mediaItemCount == 0 || currentKey == null || activeMediaId != currentKey) {
            val wasPlaying = controller.isPlaying
            val curPos = controller.currentPosition.coerceAtLeast(0L)
            syncQueueToController(queue, startPositionMs = curPos, playWhenReady = wasPlaying)
            return
        }

        val (orderedTracks, targetIndex) = computeOrderedQueue(queue)
        val targetRepeat = playerRepeatModeFor(queue.mode)

        // Fast path: if track order is identical (e.g. SEQUENTIAL <-> REPEAT_ALL <-> REPEAT_ONE), just flip repeatMode
        val orderMatches = controller.mediaItemCount == orderedTracks.size &&
            (0 until orderedTracks.size).all { i ->
                controller.getMediaItemAt(i).mediaId == orderedTracks[i].stableKey
            }

        isInternalMediaSync = true
        try {
            controller.shuffleModeEnabled = false
            controller.repeatMode = targetRepeat

            if (!orderMatches || refreshUrls) {
                val onWifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
                _uiState.update { it.copy(isOnWifi = onWifi) }
                val servers = _uiState.value.remoteServers
                val completeCacheMap = AudioCacheHolder.getCachedCompleteKeyMap()

                val beforeItems = orderedTracks.subList(0, targetIndex)
                    .map { buildMediaItem(it, servers, onWifi, completeCacheMap) }
                val afterItems = orderedTracks.subList(targetIndex + 1, orderedTracks.size)
                    .map { buildMediaItem(it, servers, onWifi, completeCacheMap) }

                val curControllerIdx = controller.currentMediaItemIndex
                val total = controller.mediaItemCount
                if (curControllerIdx + 1 < total) {
                    controller.removeMediaItems(curControllerIdx + 1, total)
                }
                if (curControllerIdx > 0) {
                    controller.removeMediaItems(0, curControllerIdx)
                }
                if (beforeItems.isNotEmpty()) {
                    controller.addMediaItems(0, beforeItems)
                }
                if (afterItems.isNotEmpty()) {
                    controller.addMediaItems(afterItems)
                }
            }
        } finally {
            isInternalMediaSync = false
        }
    }

    private fun syncQueueToController(
        queue: QueueState,
        startPositionMs: Long,
        playWhenReady: Boolean
    ) {
        val controller = mediaController ?: return
        if (queue.isEmpty) return

        val onWifi = NetworkQualityDetector.isOnUnmeteredWifi(app)
        queueOnWifi = onWifi
        _uiState.update { it.copy(isOnWifi = onWifi) }

        val (orderedTracks, targetIndex) = computeOrderedQueue(queue)
        val servers = _uiState.value.remoteServers
        val completeCacheMap = AudioCacheHolder.getCachedCompleteKeyMap()
        val safeStartMs = startPositionMs.coerceAtLeast(0L)
        val activeTrack = orderedTracks[targetIndex]
        val activeIsUncachedTranscode = activeTrack.sourceType == TrackSourceType.NAVIDROME_SUBSONIC &&
            activeTrack.stableKey !in completeCacheMap &&
            servers.firstOrNull { it.id == activeTrack.remoteServerId }?.streamPolicy(onWifi) != CellularBitratePolicy.RAW_LOSSLESS

        val useServerTimeOffset = activeIsUncachedTranscode && safeStartMs >= 1_000L
        val offsetSec = if (useServerTimeOffset) (safeStartMs / 1000L).toInt() else 0
        val playerStartMs = if (useServerTimeOffset) 0L else safeStartMs

        val mediaItems = orderedTracks.mapIndexed { idx, track ->
            buildMediaItem(
                track = track,
                servers = servers,
                isOnWifi = onWifi,
                completeCacheMap = completeCacheMap,
                timeOffsetSeconds = if (idx == targetIndex) offsetSec else 0
            )
        }

        isInternalMediaSync = true
        try {
            transcodeSeekOffsetMs = if (useServerTimeOffset) offsetSec * 1000L else 0L
            controller.shuffleModeEnabled = false
            controller.repeatMode = playerRepeatModeFor(queue.mode)
            controller.setMediaItems(mediaItems, targetIndex, playerStartMs)
            controller.playWhenReady = playWhenReady
            if (playWhenReady) {
                // Restoring a paused queue must not download audio or raise a quality prompt.
                controller.prepare()
                PlaybackServiceBridge.requestNotificationRefresh()
            }
        } finally {
            isInternalMediaSync = false
        }
    }

    private fun persistPlaybackContextAsync() {
        val state = _uiState.value
        // Store compact keys for all tracks; only embed non-Navidrome local/external fallback tracks
        val queueKeys = state.queueState.tracks.map { it.stableKey }
        val fallbackLocalQueue = state.queueState.tracks.filter {
            it.sourceType != TrackSourceType.NAVIDROME_SUBSONIC && it.sourceType != TrackSourceType.WEBDAV
        }
        val posMs = _playbackProgress.value.positionMs
        val currentKey = state.currentTrack?.stableKey
        val mode = state.queueState.mode
        val speed = state.playbackSpeed
        val recents = state.recentTrackKeys
        viewModelScope.launch {
            runCatching {
                mutateAndSaveLightState { cur ->
                    cur.copy(
                        queueTrackKeys = queueKeys,
                        queueTracks = fallbackLocalQueue,
                        currentTrackKey = currentKey,
                        lastPositionMs = posMs,
                        playbackMode = mode,
                        playbackSpeed = speed,
                        recentTrackKeys = recents
                    )
                }
            }
        }
    }

    private val controllerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) persistPlaybackContextAsync()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            if (!buffering) {
                _playbackProgress.update { p -> if (p.networkBytesPerSec == 0L) p else p.copy(networkBytesPerSec = 0L) }
            }
            _uiState.update {
                it.copy(
                    isBuffering = buffering,
                    playbackError = if (playbackState == Player.STATE_READY) null else it.playbackError
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (isInternalMediaSync || mediaItem == null) return
            transcodeSeekOffsetMs = extractMediaItemTimeOffsetMs(mediaItem)
            val targetKey = mediaItem.mediaId
            val current = _uiState.value.queueState
            val queueIdx = current.tracks.indexOfFirst { it.stableKey == targetKey }
            if (queueIdx >= 0 && queueIdx != current.currentIndex) {
                val updated = queueEngine.playAt(current, queueIdx)
                updated.currentTrack?.let { recordRecentTrack(it) }
                _playbackProgress.update {
                    it.copy(positionMs = 0L, durationMs = updated.currentTrack?.durationMs ?: 0L)
                }
                _uiState.update {
                    it.copy(
                        queueState = updated,
                        playbackError = null
                    )
                }
                updated.currentTrack?.let { loadLyricsFor(it) }
                persistPlaybackContextAsync()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            PlaybackServiceBridge.resetNetworkSpeed()
            val category = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> PlaybackErrorCategory.NETWORK_OR_MISSING

                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
                PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED -> PlaybackErrorCategory.DECODE_OR_FORMAT

                else -> PlaybackErrorCategory.UNKNOWN
            }

            val offer = _uiState.value.originalOffer
            val (title, detail) = if (offer != null) {
                "${offer.requestedKbps} kbps 暂不可用" to "请重试或选择其他音质"
            } else when (category) {
                PlaybackErrorCategory.NETWORK_OR_MISSING ->
                    "音频源不可达或文件已移除" to "请检查网络连接或本地文件状态（${error.errorCodeName}）"
                PlaybackErrorCategory.DECODE_OR_FORMAT ->
                    "音频格式解码失败" to "当前轨道编码不受系统解码器支持或文件受损（${error.errorCodeName}）"
                PlaybackErrorCategory.UNKNOWN ->
                    "播放遇到异常" to (error.localizedMessage ?: error.errorCodeName)
            }

            _playbackProgress.update { p -> if (p.networkBytesPerSec == 0L) p else p.copy(networkBytesPerSec = 0L) }
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    playbackError = PlaybackErrorUi(
                        category = category,
                        title = title,
                        detail = detail,
                        trackKey = it.currentTrack?.stableKey
                    )
                )
            }
        }
    }

    override fun onCleared() {
        runCatching { connectivity?.unregisterNetworkCallback(networkCallback) }
        // Offline downloads run inside foreground OfflineDownloadService and intentionally outlive the UI.
        persistPlaybackContextAsync()
        eqSaveJob?.cancel()
        progressJob?.cancel()
        foregroundSyncJob?.cancel()
        scanJob?.cancel()
        lyricJob?.cancel()
        updateDownloadJob?.cancel()
        mediaController?.removeListener(controllerListener)
        mediaController?.release()
        mediaController = null
        super.onCleared()
    }

    companion object {
        private const val AUTO_SYNC_RESUME_COOLDOWN_MS = 60_000L
        private const val FOREGROUND_RESUME_PROBE_COOLDOWN_MS = 30_000L
        private const val NETWORK_RECOVER_PROBE_COOLDOWN_MS = 15_000L
        private const val STARRED_POLL_INTERVAL_MS = 120_000L
        private const val LOCAL_FAVORITE_GRACE_MS = 8_000L
        private const val WEBDAV_FOREGROUND_POLL_MS = 300_000L
    }
}
