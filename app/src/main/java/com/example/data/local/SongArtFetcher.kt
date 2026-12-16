package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.core.content.ContextCompat
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.decode.DataSource
import coil.disk.DiskCache
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import coil.size.pxOrElse
import com.example.R
import com.example.data.model.SongArtModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

class SongArtKeyer : Keyer<SongArtModel> {
    override fun key(data: SongArtModel, options: Options): String {
        val w = options.size.width.pxOrElse { 512 }.coerceIn(96, 768)
        val bucket = if (w <= 240) "sm" else "lg"
        return "songart:$bucket:${data.albumArtUri}|${data.songUri}"
    }
}

class SongArtFetcher(
    private val context: Context,
    private val data: SongArtModel,
    private val options: Options,
    private val imageLoader: ImageLoader
) : Fetcher {

    @OptIn(ExperimentalCoilApi::class)
    override suspend fun fetch(): FetchResult {
        val reqWidth = options.size.width.pxOrElse { 320 }.coerceIn(96, 768)
        val reqHeight = options.size.height.pxOrElse { 320 }.coerceIn(96, 768)
        val bucket = if (reqWidth <= 240 && reqHeight <= 240) "sm" else "lg"
        val diskKey = "thumb_${bucket}_${data.albumArtUri}_${data.songUri}"

        // 1. Check Coil DiskCache first so scrolled & embedded album art never re-opens audio files
        val diskCache = imageLoader.diskCache
        if (diskCache != null && options.diskCachePolicy.readEnabled) {
            val cachedBmp = withContext(artDecodeDispatcher) {
                readBitmapFromDiskCache(diskCache, diskKey, reqWidth, reqHeight)
            }
            if (cachedBmp != null) {
                return DrawableResult(
                    drawable = BitmapDrawable(context.resources, cachedBmp),
                    isSampled = true,
                    dataSource = DataSource.DISK
                )
            }
        }

        // 2. Decode downsampled thumbnail from MediaStore / embedded art
        val bitmap = loadArtworkBitmap(context, data, reqWidth, reqHeight)

        // 3. Persist compressed thumbnail to DiskCache asynchronously on background dispatcher
        if (bitmap != null && diskCache != null && options.diskCachePolicy.writeEnabled) {
            withContext(artDecodeDispatcher) {
                writeBitmapToDiskCache(diskCache, diskKey, bitmap)
            }
        }

        val drawable = if (bitmap != null) {
            BitmapDrawable(context.resources, bitmap)
        } else {
            ContextCompat.getDrawable(context, R.drawable.img_default_album)
                ?: throw IllegalStateException("Missing default album drawable")
        }
        return DrawableResult(
            drawable = drawable,
            isSampled = bitmap != null,
            dataSource = if (bitmap != null) DataSource.DISK else DataSource.MEMORY
        )
    }

    @OptIn(ExperimentalCoilApi::class)
    private fun readBitmapFromDiskCache(
        diskCache: DiskCache,
        diskKey: String,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? = runCatching {
        diskCache.openSnapshot(diskKey)?.use { snapshot ->
            val path = snapshot.data.toFile().absolutePath
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    computeInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
                } else 1
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(path, opts)
        }
    }.getOrNull()

    @OptIn(ExperimentalCoilApi::class)
    private fun writeBitmapToDiskCache(
        diskCache: DiskCache,
        diskKey: String,
        bitmap: Bitmap
    ) {
        runCatching {
            val editor = diskCache.openEditor(diskKey) ?: return
            var committed = false
            try {
                editor.data.toFile().outputStream().buffered().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                }
                editor.commit()
                committed = true
            } finally {
                if (!committed) editor.abort()
            }
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<SongArtModel> {
        override fun create(
            data: SongArtModel,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = SongArtFetcher(context.applicationContext, data, options, imageLoader)
    }

    companion object {
        @OptIn(ExperimentalCoroutinesApi::class)
        private val artDecodeDispatcher = Dispatchers.IO.limitedParallelism(3)

        // Caches missing artwork pairs so scrolling thousands of tracks skips repeated disk/MMR probes
        private val missingArtworkCache = object : LruCache<String, Boolean>(512) {}

        fun clearMissingArtworkCache() {
            synchronized(missingArtworkCache) {
                missingArtworkCache.evictAll()
            }
        }

        suspend fun loadArtworkBitmap(
            context: Context,
            art: SongArtModel,
            maxWidth: Int = 320,
            maxHeight: Int = 320
        ): Bitmap? {
            val negKey = "${art.albumArtUri}|${art.songUri}"
            val knownMissing = synchronized(missingArtworkCache) { missingArtworkCache.get(negKey) == true }
            if (knownMissing) return null

            val bitmap = withContext(artDecodeDispatcher) {
                // 1. Try MediaStore albumart URI with bounds-first downsampling
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(art.albumArtUri)?.use { input ->
                        BitmapFactory.decodeStream(input, null, bounds)
                    }
                    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                        val decodeOpts = BitmapFactory.Options().apply {
                            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxWidth, maxHeight)
                            inPreferredConfig = Bitmap.Config.RGB_565
                        }
                        context.contentResolver.openInputStream(art.albumArtUri)?.use { input ->
                            BitmapFactory.decodeStream(input, null, decodeOpts)
                        }
                    } else null
                }.getOrNull()?.let { return@withContext it }

                // 2. On Android 10+, try ContentResolver.loadThumbnail on song URI
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching {
                        context.contentResolver.loadThumbnail(
                            art.songUri,
                            Size(maxWidth.coerceAtMost(512), maxHeight.coerceAtMost(512)),
                            null
                        )
                    }.getOrNull()?.let { return@withContext it }
                }

                // 3. Fallback to embedded picture via MediaMetadataRetriever with downsampling
                runCatching {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, art.songUri)
                        val bytes = retriever.embeddedPicture
                        if (bytes != null) {
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                            val decodeOpts = BitmapFactory.Options().apply {
                                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxWidth, maxHeight)
                                inPreferredConfig = Bitmap.Config.RGB_565
                            }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                        } else null
                    } finally {
                        retriever.release()
                    }
                }.getOrNull()
            }

            if (bitmap == null) {
                synchronized(missingArtworkCache) {
                    missingArtworkCache.put(negKey, true)
                }
            }
            return bitmap
        }

        fun computeInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
            var inSampleSize = 1
            if (height > reqHeight || width > reqWidth) {
                val halfHeight = height / 2
                val halfWidth = width / 2
                while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                    inSampleSize *= 2
                }
            }
            return inSampleSize.coerceAtLeast(1)
        }
    }
}
