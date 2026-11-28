package com.starnook.app

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.starnook.app.workers.WorkScheduler
import okio.Path.Companion.toOkioPath
import org.maplibre.android.MapLibre
import java.io.File

class StarNookApplication : Application(), SingletonImageLoader.Factory {
    lateinit var container: StarNookAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        container = StarNookAppContainer(this)
        container.errorTracker.installUncaughtExceptionHandler()
        container.notificationManager.ensureChannels()
        WorkScheduler.scheduleMaintenance(this)
        WorkScheduler.scheduleOutboxSync(this, container.cloudSyncGateway.isCloudConnected)
    }

    override fun newImageLoader(context: Context): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { container.sharedHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(context.cacheDir, "image_cache").toOkioPath())
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
