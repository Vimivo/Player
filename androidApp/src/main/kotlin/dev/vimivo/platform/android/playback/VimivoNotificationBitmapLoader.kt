@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
@file:Suppress("TooGenericExceptionCaught")

package dev.vimivo.platform.android.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.media3.common.util.BitmapLoader
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import dev.vimivo.platform.android.library.sampledArtwork
import dev.vimivo.platform.android.library.thumbnailAt
import java.util.concurrent.Executors

/**
 * Loads crisp album art AND video thumbnail frames for Android Lock Screen notifications,
 * Quick Settings Media Player, Android Auto, and OEM Dynamic Islands (HyperOS, Fluid Cloud,
 * Samsung Now Bar, Realme Mini Capsule, Android 16 Media Live Chips) — including when a video
 * is played in background audio mode ("Listen as audio").
 */
internal class VimivoNotificationBitmapLoader(private val context: Context) : BitmapLoader, AutoCloseable {
    private val executor = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

    override fun close() = executor.shutdown()

    override fun supportsMimeType(mimeType: String): Boolean =
        mimeType.startsWith("image/") || mimeType.startsWith("video/") || mimeType.startsWith("audio/")

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = executor.submit<Bitmap> {
        decodeCover(data)
            ?: throw IllegalArgumentException("Could not decode artwork bytes")
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> = executor.submit<Bitmap> {
        loadArtworkBitmap(context, uri)
            ?: throw IllegalArgumentException("No artwork available")
    }

    companion object {
        private const val TARGET_SIZE_PX = 512

        private fun decodeCover(bytes: ByteArray): Bitmap? = sampledArtwork(TARGET_SIZE_PX) { options ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        }

        fun loadArtworkBitmap(context: Context, uri: Uri): Bitmap? {
            // 1. Try direct image decoding (album art content:// or file:// image)
            runCatching {
                sampledArtwork(TARGET_SIZE_PX) { options ->
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                }?.let { return it }
            }
            // 2. Try Android 10+ MediaStore thumbnail (works cleanly for both MP3 album art & MP4 video frames!)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == "content") {
                runCatching {
                    return context.contentResolver.loadThumbnail(uri, Size(TARGET_SIZE_PX, TARGET_SIZE_PX), null)
                }
            }
            // 3. Fallback: MediaMetadataRetriever (embedded ID3 picture OR first representative video frame)
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(context, uri)
                retriever.embeddedPicture?.let { bytes ->
                    decodeCover(bytes)?.let { return it }
                }
                retriever.thumbnailAt(1_000_000L, TARGET_SIZE_PX)
                    ?: retriever.thumbnailAt(-1L, TARGET_SIZE_PX)
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
}
