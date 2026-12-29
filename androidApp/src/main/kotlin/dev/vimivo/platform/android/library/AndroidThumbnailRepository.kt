@file:Suppress("MultiLineIfElse")

package dev.vimivo.platform.android.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AndroidThumbnailRepository(private val context: Context) {
    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_KIB) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount / 1024
    }
    private val frameLock = Mutex()
    private val paletteCache = LruCache<String, Int>(MAX_PALETTE_ENTRIES)

    suspend fun load(uri: String, artworkUri: String? = null): Bitmap? = withContext(Dispatchers.IO) {
        val key = artworkUri ?: uri
        cache[key] ?: loadBitmap(key)?.also { cache.put(key, it) }
            ?: if (key != uri) cache[uri] ?: loadBitmap(uri)?.also { cache.put(uri, it) } else null
    }

    suspend fun loadFrameAt(uri: String, timeMillis: Long): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$uri@${timeMillis / 1000L}"
        frameLock.withLock {
            cache[key] ?: runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, Uri.parse(uri))
                    retriever.thumbnailAt(timeMillis * 1000L, THUMBNAIL_SIZE)
                } finally {
                    retriever.release()
                }
            }.getOrNull()?.also { cache.put(key, it) }
        }
    }

    suspend fun dominantColor(uri: String, artworkUri: String? = null): Int? {
        val key = artworkUri ?: uri
        paletteCache[key]?.let { return it }
        return load(uri, artworkUri)?.let { bitmap ->
            withContext(Dispatchers.Default) {
                var weightedRed = 0.0
                var weightedGreen = 0.0
                var weightedBlue = 0.0
                var totalWeight = 0.0
                val hsv = FloatArray(3)
                val stepX = (bitmap.width / 16).coerceAtLeast(1)
                val stepY = (bitmap.height / 16).coerceAtLeast(1)
                for (x in 0 until bitmap.width step stepX) for (y in 0 until bitmap.height step stepY) {
                    val color = bitmap.getPixel(x, y)
                    android.graphics.Color.colorToHSV(color, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    // Favor vibrant mid-bright artwork hues so glass tints look luminous instead of muddy gray.
                    val weight = if (value in 0.14f..0.92f) {
                        0.15 + (sat * sat * 3.0)
                    } else {
                        0.05
                    }
                    weightedRed += android.graphics.Color.red(color) * weight
                    weightedGreen += android.graphics.Color.green(color) * weight
                    weightedBlue += android.graphics.Color.blue(color) * weight
                    totalWeight += weight
                }
                if (totalWeight <= 0.0) null else android.graphics.Color.rgb(
                    (weightedRed / totalWeight).toInt().coerceIn(0, 255),
                    (weightedGreen / totalWeight).toInt().coerceIn(0, 255),
                    (weightedBlue / totalWeight).toInt().coerceIn(0, 255),
                ).also { paletteCache.put(key, it) }
            }
        }
    }

    fun clear() {
        cache.evictAll()
        paletteCache.evictAll()
    }

    private fun loadBitmap(value: String): Bitmap? = runCatching {
        val uri = Uri.parse(value)
        val systemThumb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                context.contentResolver.loadThumbnail(uri, Size(THUMBNAIL_SIZE, THUMBNAIL_SIZE), CancellationSignal())
            }.getOrNull()
        } else {
            null
        }
        systemThumb
            ?: runCatching { decodeUri(uri) }.getOrNull()
            ?: MediaMetadataRetriever().let { retriever ->
                try {
                    retriever.setDataSource(context, uri)
                    retriever.embeddedPicture?.let(::decodeBytes)
                        ?: retriever.thumbnailAt(0, THUMBNAIL_SIZE)
                } finally {
                    retriever.release()
                }
            }
    }.getOrNull()

    private fun decodeUri(uri: Uri): Bitmap? = sampledArtwork(THUMBNAIL_SIZE) { options ->
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    private fun decodeBytes(bytes: ByteArray): Bitmap? = sampledArtwork(THUMBNAIL_SIZE) { options ->
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    companion object {
        private const val MAX_CACHE_KIB = 16 * 1024
        private const val MAX_PALETTE_ENTRIES = 128
        private const val THUMBNAIL_SIZE = 256
    }
}
