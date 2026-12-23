package com.luxiaozhouljt.hifimusic.data

import android.content.Context
import androidx.core.util.AtomicFile
import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.RemoteServerConfig
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.UserPlaylist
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
    val queueTracks: List<Track> = emptyList(),
    val currentTrackKey: String? = null,
    val lastPositionMs: Long = 0L,
    val playbackMode: PlaybackMode = PlaybackMode.REPEAT_ALL,
    val playbackSpeed: Float = 1.0f,
    val favoriteKeys: Set<String> = emptySet(),
    val recentTrackKeys: List<String> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val remoteServers: List<RemoteServerConfig> = emptyList(),
    val remoteTracksCache: List<Track> = emptyList(),
    val customLyricsByTrackKey: Map<String, String> = emptyMap(),
    val eqEnabled: Boolean = false,
    val eqPresetIndex: Int = 0,
    val eqBandLevelsMb: List<Int> = emptyList(),
    val localMinDurationMs: Long = 15_000L,
    val excludedFolders: Set<String> = emptySet()
)

/**
 * Atomic disk persistence repository backed by [AtomicFile] in app internal storage.
 * All mutations flush to disk BEFORE updating in-memory UI state.
 */
class AppStateRepository(context: Context) {

    private val stateFile = File(context.filesDir, "vinyl_hifi_state_v2.json")
    private val atomicFile = AtomicFile(stateFile)
    private val writeMutex = Mutex()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    suspend fun load(): PersistedAppState = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            if (!stateFile.exists()) return@withLock PersistedAppState()
            runCatching {
                val bytes = atomicFile.readFully()
                json.decodeFromString<PersistedAppState>(bytes.toString(Charsets.UTF_8))
            }.getOrDefault(PersistedAppState())
        }
    }

    suspend fun save(state: PersistedAppState) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val payload = json.encodeToString(state).toByteArray(Charsets.UTF_8)
            var fos: java.io.FileOutputStream? = null
            try {
                fos = atomicFile.startWrite()
                fos.write(payload)
                fos.flush()
                atomicFile.finishWrite(fos)
            } catch (e: Throwable) {
                fos?.let { atomicFile.failWrite(it) }
                throw e
            }
        }
    }
}
