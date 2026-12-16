package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.data.local.MediaStoreAudioScanner
import com.example.data.local.MusicDatabase
import com.example.data.local.SongArtFetcher
import com.example.data.local.SongArtKeyer
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.MusicRepository
import com.example.playback.EqualizerController
import com.example.playback.PlaybackController
import com.example.util.LocaleHelper

class AppContainer(context: Context) {
    private val database = MusicDatabase.create(context)
    private val scanner = MediaStoreAudioScanner(context)
    private val prefs = UserPreferencesDataStore(context)

    val repository = MusicRepository(
        scanner = scanner,
        dao = database.musicDao(),
        prefs = prefs
    )

    val equalizerController = EqualizerController()
    val playbackController = PlaybackController(context, repository)
}

class MusicApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun attachBaseContext(base: Context) {
        val lang = LocaleHelper.getSavedLanguageSync(base)
        super.attachBaseContext(LocaleHelper.applyLocaleToContext(base, lang))
    }

    override fun onCreate() {
        super.onCreate()
        val lang = LocaleHelper.getSavedLanguageSync(this)
        LocaleHelper.updateResourcesLocale(this, lang)
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(SongArtKeyer())
                add(SongArtFetcher.Factory(this@MusicApplication))
            }
            .memoryCache {
                coil.memory.MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                coil.disk.DiskCache.Builder()
                    .directory(cacheDir.resolve("artwork_cache"))
                    .maxSizeBytes(96L * 1024 * 1024)
                    .build()
            }
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(140)
            .build()
    }
}
