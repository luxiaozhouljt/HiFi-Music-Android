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
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.luxiaozhouljt.hifimusic.core.model.Track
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
            .setUserAgent("VinylHiFi/2.0 (Android; Media3)")
            .apply {
                if (networkTransferListener != null) setTransferListener(networkTransferListener)
            }

        return CacheDataSource.Factory()
            .setCache(getSimpleCache(context.applicationContext))
            .setUpstreamDataSourceFactory(okHttpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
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
        onTrackDone: (doneCount: Int, totalCount: Int, track: Track) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val remoteTracks = tracks.filter {
            val u = it.uri.lowercase()
            u.startsWith("http://") || u.startsWith("https://")
        }
        if (remoteTracks.isEmpty()) return@withContext 0

        val cacheDataSource = createHttpCacheDataSourceFactory(context).createDataSourceForDownloading()
        var succeeded = 0
        remoteTracks.forEachIndexed { idx, track ->
            val ok = runCatching {
                val spec = DataSpec.Builder()
                    .setUri(Uri.parse(track.uri))
                    .setKey(track.uri)
                    .build()
                val writer = CacheWriter(cacheDataSource, spec, null, null)
                writer.cache()
                true
            }.getOrDefault(false)
            if (ok) succeeded++
            onTrackDone(idx + 1, remoteTracks.size, track)
        }
        succeeded
    }

    fun findCachedTrackKeys(context: Context, tracks: List<Track>): Set<String> {
        val cache = runCatching { getSimpleCache(context) }.getOrNull() ?: return emptySet()
        val cachedKeys = HashSet<String>()
        tracks.forEach { track ->
            val u = track.uri
            if (u.startsWith("http://", true) || u.startsWith("https://", true)) {
                val cached = runCatching {
                    cache.getCachedBytes(u, 0L, C.LENGTH_UNSET.toLong()) > 16_384L
                }.getOrDefault(false)
                if (cached) cachedKeys += track.stableKey
            }
        }
        return cachedKeys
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
            getImageCacheDir(context).listFiles()?.forEach { it.deleteRecursively() }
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
