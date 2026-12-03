package com.ivor.ivormusic

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.ivor.ivormusic.data.ArtistInfoRepository
import com.ivor.ivormusic.data.CrashReporter
import com.ivor.ivormusic.data.EmbeddedArtworkFetcher
import okhttp3.OkHttpClient
import java.io.IOException

class IvorMusicApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        // Installed before anything else can crash, so the bug reporter has a
        // file to offer on the next launch. It wraps - never replaces - the
        // platform handler.
        CrashReporter.install(this)
        // Reconcile the persisted periodic job with the user's current opt-in.
        // The setting handler does the same immediately when the value changes.
        com.ivor.ivormusic.work.ScheduledBackupWorker.sync(this)
    }

    /**
     * The one Coil loader for the whole process. AsyncImage and every direct
     * ImageRequest (artwork color extraction, notification artwork)
     * resolve to this instance through Context.imageLoader, so they share one
     * memory cache, one disk cache and one connection pool instead of each
     * call site building its own loader.
     */
    override fun newImageLoader(): ImageLoader {
        val builder = ImageLoader.Builder(this)
            .components {
                add(EmbeddedArtworkFetcher.Factory())
                add(EmbeddedArtworkFetcher.ArtworkKeyer())
            }
        builder.okHttpClient {
            OkHttpClient.Builder()
                .followRedirects(false)
                .addInterceptor { chain ->
                    val request = chain.request()
                    if (!request.url.isHttps || request.url.host !in ArtistInfoRepository.ALLOWED_HOSTS) {
                        throw IOException("Image host is not allowed in Local Edition")
                    }
                    chain.proceed(
                        request.newBuilder().header("User-Agent", ArtistInfoRepository.USER_AGENT).build()
                    )
                }
                .build()
        }
        return builder.build()
    }
}
