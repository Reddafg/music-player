package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import com.example.data.local.SongArtFetcher
import com.example.data.model.Song
import com.example.data.model.SongArtModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class ArtworkPalette(
    val dominant: Color,
    val vibrant: Color,
    val darkMuted: Color,
    val accent: Color,
    val bitmap: Bitmap? = null
)

object PaletteExtractor {
    private val cache = LruCache<String, ArtworkPalette>(24)

    suspend fun extract(
        context: Context,
        song: Song?,
        fallbackAccent: Color
    ): ArtworkPalette = withContext(Dispatchers.Default) {
        if (song == null) {
            return@withContext ArtworkPalette(
                dominant = fallbackAccent.copy(alpha = 0.35f),
                vibrant = fallbackAccent,
                darkMuted = Color(0xFF101018),
                accent = fallbackAccent,
                bitmap = null
            )
        }
        val cacheKey = "${song.albumId}_${fallbackAccent.toArgb()}"
        cache.get(cacheKey)?.let { cached ->
            if (cached.bitmap == null || !cached.bitmap.isRecycled) {
                return@withContext cached
            }
        }

        val artModel = SongArtModel(song.contentUri, song.albumArtUri, song.filePath)
        val bitmap = SongArtFetcher.loadArtworkBitmap(context, artModel, maxWidth = 128, maxHeight = 128)
        if (bitmap == null) {
            return@withContext ArtworkPalette(
                dominant = fallbackAccent.copy(alpha = 0.45f),
                vibrant = fallbackAccent,
                darkMuted = Color(0xFF121024),
                accent = fallbackAccent,
                bitmap = null
            )
        }

        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val vibrantInt = palette.getVibrantColor(
            palette.getLightVibrantColor(
                palette.getDominantColor(0xFF6D4AFF.toInt())
            )
        )
        val dominantInt = palette.getDominantColor(vibrantInt)
        val darkMutedInt = palette.getDarkMutedColor(
            palette.getDarkVibrantColor(0xFF101018.toInt())
        )

        val blurredBitmap = createBlurredThumbnail(bitmap, targetSize = 72, radius = 6)
        if (blurredBitmap !== bitmap) {
            bitmap.recycle()
        }

        val result = ArtworkPalette(
            dominant = Color(dominantInt),
            vibrant = Color(vibrantInt),
            darkMuted = Color(darkMutedInt),
            accent = ensureReadableAccent(Color(vibrantInt), fallbackAccent),
            bitmap = blurredBitmap
        )
        cache.put(cacheKey, result)
        result
    }

    private fun createBlurredThumbnail(source: Bitmap, targetSize: Int, radius: Int): Bitmap {
        val scaled = Bitmap.createScaledBitmap(source, targetSize, targetSize, true)
        val mutable = if (scaled.isMutable && scaled.config == Bitmap.Config.ARGB_8888) {
            scaled
        } else {
            val copy = scaled.copy(Bitmap.Config.ARGB_8888, true)
            if (scaled !== source) scaled.recycle()
            copy
        }
        val w = mutable.width
        val h = mutable.height
        val pixels = IntArray(w * h)
        mutable.getPixels(pixels, 0, w, 0, 0, w, h)
        stackBlurPixels(pixels, w, h, radius)
        mutable.setPixels(pixels, 0, w, 0, 0, w, h)
        return mutable
    }

    private fun ensureReadableAccent(candidate: Color, fallback: Color): Color {
        val luminance = (0.299f * candidate.red + 0.587f * candidate.green + 0.114f * candidate.blue)
        return if (luminance < 0.18f || luminance > 0.88f) fallback else candidate
    }
}

/**
 * Fast two-pass separable box blur operating purely on primitive pixel arrays (< 0.5ms for 72x72).
 * Eliminates per-frame GPU RenderEffect blur overhead in Now Playing.
 */
fun stackBlurPixels(pixels: IntArray, width: Int, height: Int, radius: Int) {
    if (width <= 0 || height <= 0 || radius <= 0 || pixels.size < width * height) return
    val temp = IntArray(width * height)
    repeat(2) {
        boxBlurHorizontal(pixels, temp, width, height, radius)
        boxBlurVertical(temp, pixels, width, height, radius)
    }
}

private fun boxBlurHorizontal(
    src: IntArray,
    dst: IntArray,
    width: Int,
    height: Int,
    radius: Int
) {
    val window = radius * 2 + 1
    for (y in 0 until height) {
        val rowOffset = y * width
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (k in -radius..radius) {
            val x = k.coerceIn(0, width - 1)
            val p = src[rowOffset + x]
            rSum += (p ushr 16) and 0xFF
            gSum += (p ushr 8) and 0xFF
            bSum += p and 0xFF
        }
        for (x in 0 until width) {
            val a = src[rowOffset + x] and (0xFF shl 24)
            dst[rowOffset + x] = a or
                ((rSum / window) shl 16) or
                ((gSum / window) shl 8) or
                (bSum / window)

            val outX = (x - radius).coerceIn(0, width - 1)
            val inX = (x + radius + 1).coerceIn(0, width - 1)
            val pOut = src[rowOffset + outX]
            val pIn = src[rowOffset + inX]
            rSum += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
            gSum += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
            bSum += (pIn and 0xFF) - (pOut and 0xFF)
        }
    }
}

private fun boxBlurVertical(
    src: IntArray,
    dst: IntArray,
    width: Int,
    height: Int,
    radius: Int
) {
    val window = radius * 2 + 1
    for (x in 0 until width) {
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (k in -radius..radius) {
            val y = k.coerceIn(0, height - 1)
            val p = src[y * width + x]
            rSum += (p ushr 16) and 0xFF
            gSum += (p ushr 8) and 0xFF
            bSum += p and 0xFF
        }
        for (y in 0 until height) {
            val idx = y * width + x
            val a = src[idx] and (0xFF shl 24)
            dst[idx] = a or
                ((rSum / window) shl 16) or
                ((gSum / window) shl 8) or
                (bSum / window)

            val outY = (y - radius).coerceIn(0, height - 1)
            val inY = (y + radius + 1).coerceIn(0, height - 1)
            val pOut = src[outY * width + x]
            val pIn = src[inY * width + x]
            rSum += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
            gSum += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
            bSum += (pIn and 0xFF) - (pOut and 0xFF)
        }
    }
}

