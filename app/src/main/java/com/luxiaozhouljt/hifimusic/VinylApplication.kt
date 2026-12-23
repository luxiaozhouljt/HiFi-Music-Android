package com.luxiaozhouljt.hifimusic

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.luxiaozhouljt.hifimusic.data.AppStateRepository
import com.luxiaozhouljt.hifimusic.player.AudioCacheHolder
import okio.Path.Companion.toOkioPath

class VinylApplication : Application(), SingletonImageLoader.Factory {

    lateinit var stateRepository: AppStateRepository
        private set

    override fun onCreate() {
        super.onCreate()
        stateRepository = AppStateRepository(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val imageCacheDir = AudioCacheHolder.getImageCacheDir(this).apply { mkdirs() }
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(imageCacheDir.toOkioPath())
                    .maxSizeBytes(96L * 1024L * 1024L)
                    .build()
            }
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { AudioCacheHolder.sharedOkHttpClient }
                    )
                )
            }
            .crossfade(true)
            .build()
    }
}
