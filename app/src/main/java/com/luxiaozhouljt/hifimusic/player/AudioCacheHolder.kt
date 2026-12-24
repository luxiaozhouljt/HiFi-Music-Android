package com.luxiaozhouljt.hifimusic.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import coil3.SingletonImageLoader
import com.luxiaozhouljt.hifimusic.BuildConfig
import com.luxiaozhouljt.hifimusic.core.model.RemoteServerConfig
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.TrackSourceType
import com.luxiaozhouljt.hifimusic.core.remote.SubsonicProtocol
import com.luxiaozhouljt.hifimusic.data.RemoteAuthRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

data class CacheStats(
    val audioCacheBytes: Long = 0L,
    val imageCacheBytes: Long = 0L
) {
    val totalBytes: Long get() = audioCacheBytes + imageCacheBytes
}

data class ResolvedStreamSpec(
    val uri: String,
    val cacheKey: String,
    val isAlreadyCached: Boolean
)

@OptIn(UnstableApi::class)
object AudioCacheHolder {

    private const val MAX_AUDIO_CACHE_BYTES = 1024L * 1024L * 1024L // 1 GB for offline lossless albums

    @Volatile
    private var simpleCache: SimpleCache? = null

    val sharedOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val existingAuth = original.header("Authorization")
                val injectedAuth = if (existingAuth == null) {
                    RemoteAuthRegistry.authHeaderForUrl(original.url.toString())
                } else {
                    null
                }
                if (injectedAuth != null) {
                    chain.proceed(original.newBuilder().header("Authorization", injectedAuth).build())
                } else {
                    chain.proceed(original)
                }
            }
            .build()
    }

    fun getAudioCacheDir(context: Context): File = File(context.cacheDir, "audio_cache")
    fun getImageCacheDir(context: Context): File = File(context.cacheDir, "image_cache")

    @Synchronized
    fun getSimpleCache(context: Context): SimpleCache {
        return simpleCache ?: run {
            val dir = getAudioCacheDir(context.applicationContext).apply { mkdirs() }
            val dbProvider = StandaloneDatabaseProvider(context.applicationContext)
            SimpleCache(dir, LeastRecentlyUsedCacheEvictor(MAX_AUDIO_CACHE_BYTES), dbProvider).also {
                simpleCache = it
            }
        }
    }

    fun createHttpCacheDataSourceFactory(
        context: Context,
        networkTransferListener: TransferListener? = null
    ): CacheDataSource.Factory {
        val okHttpFactory = OkHttpDataSource.Factory(sharedOkHttpClient)
            .setUserAgent("XingXian/${BuildConfig.VERSION_NAME} (Android; Media3)")
            .apply {
                if (networkTransferListener != null) setTransferListener(networkTransferListener)
            }

        return CacheDataSource.Factory()
            .setCache(getSimpleCache(context.applicationContext))
            .setUpstreamDataSourceFactory(okHttpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun cacheKeyFor(track: Track, variant: String = "raw"): String {
        return if (track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC) {
            "${track.stableKey}:$variant"
        } else {
            track.stableKey
        }
    }

    fun isCacheKeyComplete(cache: SimpleCache, cacheKey: String): Boolean {
        val contentLength = ContentMetadata.getContentLength(cache.getContentMetadata(cacheKey))
        if (contentLength <= 0L) return false
        val cachedBytes = cache.getCachedBytes(cacheKey, 0L, contentLength)
        return cachedBytes >= contentLength
    }

    fun findBestCompleteCacheKey(context: Context, track: Track): String? {
        if (!track.isRemoteStream) return null
        val cache = runCatching { getSimpleCache(context) }.getOrNull() ?: return null
        val rawKey = cacheKeyFor(track, "raw")
        if (runCatching { isCacheKeyComplete(cache, rawKey) }.getOrDefault(false)) return rawKey
        if (rawKey != track.stableKey && runCatching { isCacheKeyComplete(cache, track.stableKey) }.getOrDefault(false)) {
            return track.stableKey
        }
        val prefix = "${track.stableKey}:"
        val matchingKeys = runCatching { cache.keys.filter { it.startsWith(prefix) } }.getOrDefault(emptyList())
        return matchingKeys.firstOrNull { key ->
            runCatching { isCacheKeyComplete(cache, key) }.getOrDefault(false)
        }
    }

    fun buildCompleteCacheKeyMap(context: Context): Map<String, String> {
        val cache = runCatching { getSimpleCache(context) }.getOrNull() ?: return emptyMap()
        val allKeys = runCatching { cache.keys.toList() }.getOrDefault(emptyList())
        if (allKeys.isEmpty()) return emptyMap()

        val result = HashMap<String, String>()
        for (key in allKeys) {
            val complete = runCatching { isCacheKeyComplete(cache, key) }.getOrDefault(false)
            if (!complete) continue
            val lastColon = key.lastIndexOf(':')
            val isVariantKey = lastColon > 0 && run {
                val suffix = key.substring(lastColon + 1)
                suffix == "raw" || suffix.startsWith("mp3_")
            }
            val baseKey = if (isVariantKey) key.substring(0, lastColon) else key
            val existing = result[baseKey]
            // Prefer raw lossless cache over transcoded cache if both exist
            if (existing == null || key.endsWith(":raw")) {
                result[baseKey] = key
            }
        }
        return result
    }

    fun resolveStreamSpecFast(
        track: Track,
        servers: List<RemoteServerConfig>,
        isOnWifi: Boolean,
        completeCacheKeyMap: Map<String, String>
    ): ResolvedStreamSpec {
        if (!track.isRemoteStream) {
            return ResolvedStreamSpec(uri = track.uri, cacheKey = track.stableKey, isAlreadyCached = true)
        }
        val liveUri = SubsonicProtocol.resolvePlaybackUri(track, servers, isOnWifi)
        val completedKey = completeCacheKeyMap[track.stableKey]
        if (completedKey != null) {
            return ResolvedStreamSpec(uri = liveUri, cacheKey = completedKey, isAlreadyCached = true)
        }
        val variant = if (track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC) {
            val server = servers.firstOrNull { it.id == track.remoteServerId }
            if (server != null) SubsonicProtocol.buildStreamVariantKey(server, isOnWifi) else "raw"
        } else {
            "raw"
        }
        return ResolvedStreamSpec(
            uri = liveUri,
            cacheKey = cacheKeyFor(track, variant),
            isAlreadyCached = false
        )
    }

    fun resolveStreamSpec(
        context: Context,
        track: Track,
        servers: List<RemoteServerConfig>,
        isOnWifi: Boolean
    ): ResolvedStreamSpec {
        if (!track.isRemoteStream) {
            return ResolvedStreamSpec(uri = track.uri, cacheKey = track.stableKey, isAlreadyCached = true)
        }
        val liveUri = SubsonicProtocol.resolvePlaybackUri(track, servers, isOnWifi)
        val completedKey = findBestCompleteCacheKey(context, track)
        if (completedKey != null) {
            return ResolvedStreamSpec(uri = liveUri, cacheKey = completedKey, isAlreadyCached = true)
        }
        val variant = if (track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC) {
            val server = servers.firstOrNull { it.id == track.remoteServerId }
            if (server != null) SubsonicProtocol.buildStreamVariantKey(server, isOnWifi) else "raw"
        } else {
            "raw"
        }
        return ResolvedStreamSpec(
            uri = liveUri,
            cacheKey = cacheKeyFor(track, variant),
            isAlreadyCached = false
        )
    }

    fun createRoutingDataSourceFactory(
        context: Context,
        networkTransferListener: TransferListener
    ): DataSource.Factory {
        val appContext = context.applicationContext
        val cacheFactory = createHttpCacheDataSourceFactory(appContext, networkTransferListener)
        val localFactory = DefaultDataSource.Factory(appContext)

        return DataSource.Factory {
            RoutingMediaDataSource(
                httpDataSource = cacheFactory.createDataSource(),
                localDataSource = localFactory.createDataSource()
            )
        }
    }

    suspend fun preCacheTracks(
        context: Context,
        tracks: List<Track>,
        servers: List<RemoteServerConfig>,
        isOnWifi: Boolean,
        onTrackDone: (doneCount: Int, totalCount: Int, track: Track) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val remoteTracks = tracks.filter { it.isRemoteStream }
        if (remoteTracks.isEmpty()) return@withContext 0

        val cache = getSimpleCache(context)
        val cacheDataSource = createHttpCacheDataSourceFactory(context).createDataSourceForDownloading()
        var succeeded = 0
        remoteTracks.forEachIndexed { idx, track ->
            val streamSpec = resolveStreamSpec(context, track, servers, isOnWifi)
            val ok = if (streamSpec.isAlreadyCached) {
                true
            } else if (streamSpec.uri.startsWith("http://", true) || streamSpec.uri.startsWith("https://", true)) {
                runCatching {
                    val dataSpec = DataSpec.Builder()
                        .setUri(Uri.parse(streamSpec.uri))
                        .setKey(streamSpec.cacheKey)
                        .build()
                    val writer = CacheWriter(cacheDataSource, dataSpec, null, null)
                    writer.cache()
                    isCacheKeyComplete(cache, streamSpec.cacheKey)
                }.getOrDefault(false)
            } else {
                false
            }
            if (ok) succeeded++
            onTrackDone(idx + 1, remoteTracks.size, track)
        }
        succeeded
    }

    fun findCachedTrackKeys(context: Context, tracks: List<Track>): Set<String> {
        val cache = runCatching { getSimpleCache(context) }.getOrNull() ?: return emptySet()
        val allKeys = runCatching { cache.keys.toList() }.getOrDefault(emptyList())
        if (allKeys.isEmpty()) return emptySet()

        val completedBaseKeys = HashSet<String>(allKeys.size)
        for (key in allKeys) {
            val complete = runCatching { isCacheKeyComplete(cache, key) }.getOrDefault(false)
            if (complete) {
                completedBaseKeys += key
                val lastColon = key.lastIndexOf(':')
                if (lastColon > 0) {
                    val suffix = key.substring(lastColon + 1)
                    if (suffix == "raw" || suffix.startsWith("mp3_")) {
                        completedBaseKeys += key.substring(0, lastColon)
                    }
                }
            }
        }
        if (completedBaseKeys.isEmpty()) return emptySet()

        val cachedTrackKeys = HashSet<String>()
        tracks.forEach { track ->
            if (track.isRemoteStream && track.stableKey in completedBaseKeys) {
                cachedTrackKeys += track.stableKey
            }
        }
        return cachedTrackKeys
    }

    suspend fun computeCacheStats(context: Context): CacheStats = withContext(Dispatchers.IO) {
        val audioBytes = directorySizeBytes(getAudioCacheDir(context))
        val imageBytes = directorySizeBytes(getImageCacheDir(context))
        CacheStats(audioCacheBytes = audioBytes, imageCacheBytes = imageBytes)
    }

    suspend fun clearAllCaches(context: Context): CacheStats = withContext(Dispatchers.IO) {
        runCatching {
            val cache = getSimpleCache(context)
            cache.keys.toList().forEach { key ->
                runCatching { cache.removeResource(key) }
            }
        }
        runCatching {
            val loader = SingletonImageLoader.get(context)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        computeCacheStats(context)
    }

    private fun directorySizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { file ->
            if (file.isFile) total += file.length()
        }
        return total
    }

    private class RoutingMediaDataSource(
        private val httpDataSource: DataSource,
        private val localDataSource: DataSource
    ) : DataSource {
        private var active: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
            httpDataSource.addTransferListener(transferListener)
            localDataSource.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val scheme = dataSpec.uri.scheme?.lowercase()
            val chosen = if (scheme == "http" || scheme == "https") httpDataSource else localDataSource
            active = chosen
            return chosen.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return active?.read(buffer, offset, length) ?: -1
        }

        override fun getUri(): Uri? = active?.uri

        override fun getResponseHeaders(): MutableMap<String, MutableList<String>> {
            return active?.responseHeaders ?: mutableMapOf()
        }

        override fun close() {
            active?.close()
            active = null
        }
    }
}
