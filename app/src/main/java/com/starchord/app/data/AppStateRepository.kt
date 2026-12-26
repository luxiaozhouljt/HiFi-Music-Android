package com.starchord.app.data

import android.content.Context
import androidx.core.util.AtomicFile
import com.starchord.app.core.model.CellularBitratePolicy
import com.starchord.app.core.model.OfflineCacheLimitPolicy
import com.starchord.app.core.model.PlaybackMode
import com.starchord.app.core.model.RemoteServerConfig
import com.starchord.app.core.model.Track
import com.starchord.app.core.model.UserPlaylist
import com.starchord.app.core.portal.CloudPortalConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class PersistedAppState(
    val queueTrackKeys: List<String> = emptyList(),
    val queueTracks: List<Track> = emptyList(),
    val currentTrackKey: String? = null,
    val lastPositionMs: Long = 0L,
    val playbackMode: PlaybackMode = PlaybackMode.REPEAT_ALL,
    val playbackSpeed: Float = 1.0f,
    val favoriteKeys: Set<String> = emptySet(),
    val recentTrackKeys: List<String> = emptyList(),
    val explicitOfflineTrackKeys: Set<String> = emptySet(),
    val offlineCacheQuality: CellularBitratePolicy = CellularBitratePolicy.RAW_LOSSLESS,
    val offlineCacheLimit: OfflineCacheLimitPolicy = OfflineCacheLimitPolicy.GB_2,
    val playlists: List<UserPlaylist> = emptyList(),
    val remoteServers: List<RemoteServerConfig> = emptyList(),
    val remoteTracksCache: List<Track> = emptyList(),
    val customLyricsByTrackKey: Map<String, String> = emptyMap(),
    val eqEnabled: Boolean = false,
    val eqPresetIndex: Int = 0,
    val eqBandLevelsMb: List<Int> = emptyList(),
    val bassBoostEnabled: Boolean = false,
    val bassBoostStrength: Int = 450,
    val stereoBalance: Float = 0f,
    val localMinDurationMs: Long = 15_000L,
    val excludedFolders: Set<String> = emptySet(),
    val feedbackEndpointUrl: String = "",
    val cloudPortalConfig: CloudPortalConfig = CloudPortalConfig(),
    val skippedUpdateVersionCode: Int = 0,
    val lastUpdateCheckMs: Long = 0L
)

@Serializable
private data class RemoteCatalogCacheFile(
    val tracks: List<Track> = emptyList()
)

data class LoadedAppState(
    val state: PersistedAppState,
    val migratedFromLegacyV2: Boolean = false
)

/**
 * Atomic split disk persistence repository backed by [AtomicFile] in app internal storage:
 * - Light state (`starchord_state_v3.json`): playback progress, queue keys, EQ/balance, playlists, servers.
 * - Heavy remote catalog (`starchord_remote_catalog_v3.json`): synced remote track metadata (only rewritten on server sync).
 * Automatically migrates legacy monolithic `vinyl_hifi_state_v2.json` on first load.
 */
class AppStateRepository(context: Context) {

    private val legacyV2File = File(context.filesDir, "vinyl_hifi_state_v2.json")
    private val lightStateFile = File(context.filesDir, "starchord_state_v3.json")
    private val remoteCatalogFile = File(context.filesDir, "starchord_remote_catalog_v3.json")

    private val legacyAtomic = AtomicFile(legacyV2File)
    private val lightAtomic = AtomicFile(lightStateFile)
    private val catalogAtomic = AtomicFile(remoteCatalogFile)

    private val lightMutex = Mutex()
    private val catalogMutex = Mutex()
    private var cachedLightState: PersistedAppState? = null

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    suspend fun load(): PersistedAppState = loadWithMeta().state

    suspend fun loadWithMeta(): LoadedAppState = withContext(Dispatchers.IO) {
        lightMutex.withLock {
            catalogMutex.withLock {
                if (lightStateFile.exists()) {
                    val light = runCatching {
                        val bytes = lightAtomic.readFully()
                        json.decodeFromString<PersistedAppState>(bytes.toString(Charsets.UTF_8))
                    }.getOrDefault(PersistedAppState())

                    val hasSeparateCatalog = remoteCatalogFile.exists()
                    val remoteCatalog = if (hasSeparateCatalog) {
                        runCatching {
                            val bytes = catalogAtomic.readFully()
                            json.decodeFromString<RemoteCatalogCacheFile>(bytes.toString(Charsets.UTF_8)).tracks
                        }.getOrDefault(emptyList())
                    } else {
                        light.remoteTracksCache
                    }
                    val needsSplitWrite = !hasSeparateCatalog && light.remoteTracksCache.isNotEmpty()
                    cachedLightState = light.copy(remoteTracksCache = emptyList())
                    return@withLock LoadedAppState(
                        state = light.copy(remoteTracksCache = remoteCatalog),
                        migratedFromLegacyV2 = needsSplitWrite
                    )
                }

                // Seamless migration from legacy v2 monolithic state file
                if (legacyV2File.exists()) {
                    val migrated = runCatching {
                        val bytes = legacyAtomic.readFully()
                        json.decodeFromString<PersistedAppState>(bytes.toString(Charsets.UTF_8))
                    }.getOrDefault(PersistedAppState())
                    cachedLightState = migrated.copy(remoteTracksCache = emptyList())
                    return@withLock LoadedAppState(
                        state = migrated,
                        migratedFromLegacyV2 = true
                    )
                }

                LoadedAppState(
                    state = PersistedAppState().also { cachedLightState = it },
                    migratedFromLegacyV2 = false
                )
            }
        }
    }

    /**
     * Atomically reads-modifies-writes the lightweight app state under [lightMutex],
     * keeping [MusicViewModel] and background [OfflineDownloadService] 100% race-free.
     */
    suspend fun updateLightState(
        transform: (PersistedAppState) -> PersistedAppState
    ): PersistedAppState = withContext(Dispatchers.IO) {
        lightMutex.withLock {
            val base = cachedLightState ?: run {
                if (lightStateFile.exists()) {
                    runCatching {
                        val bytes = lightAtomic.readFully()
                        json.decodeFromString<PersistedAppState>(bytes.toString(Charsets.UTF_8))
                            .copy(remoteTracksCache = emptyList())
                    }.getOrDefault(PersistedAppState())
                } else {
                    PersistedAppState()
                }
            }
            val next = transform(base).copy(remoteTracksCache = emptyList())
            cachedLightState = next
            writeAtomically(lightAtomic, json.encodeToString(next).toByteArray(Charsets.UTF_8))
            next
        }
    }

    /**
     * Saves only lightweight app state (strips heavy remoteTracksCache so 5s progress saves write <20 KB).
     */
    suspend fun saveLightState(state: PersistedAppState) = withContext(Dispatchers.IO) {
        val compact = state.copy(remoteTracksCache = emptyList())
        lightMutex.withLock {
            cachedLightState = compact
            writeAtomically(lightAtomic, json.encodeToString(compact).toByteArray(Charsets.UTF_8))
        }
    }

    /**
     * Saves synced remote catalog separately (invoked only when remote servers sync or are deleted).
     */
    suspend fun saveRemoteCatalog(remoteTracks: List<Track>) = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(RemoteCatalogCacheFile(remoteTracks)).toByteArray(Charsets.UTF_8)
        catalogMutex.withLock {
            writeAtomically(catalogAtomic, payload)
        }
    }

    private fun writeAtomically(target: AtomicFile, payload: ByteArray) {
        var fos: java.io.FileOutputStream? = null
        try {
            fos = target.startWrite()
            fos.write(payload)
            fos.flush()
            target.finishWrite(fos)
        } catch (e: Throwable) {
            fos?.let { target.failWrite(it) }
            throw e
        }
    }
}
