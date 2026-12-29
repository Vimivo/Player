package dev.vimivo.platform.android.library

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build

/** Probe dimensions before allocating pixels, including for embedded album covers. */
internal fun sampledArtwork(target: Int, decode: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(options)
    val edge = maxOf(options.outWidth, options.outHeight)
    if (options.outWidth <= 0 || options.outHeight <= 0) return null
    options.inJustDecodeBounds = false
    options.inSampleSize = 1
    while (edge / options.inSampleSize > target) options.inSampleSize *= 2
    return decode(options)
}

internal fun MediaMetadataRetriever.thumbnailAt(timeMicros: Long, target: Int): Bitmap? {
    val option = MediaMetadataRetriever.OPTION_CLOSEST_SYNC
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        runCatching { getScaledFrameAtTime(timeMicros, option, target, target) }.getOrNull()?.let { return it }
    }
    // API 26 and failed scaled decodes would allocate a full frame. Skip unknown or large sources.
    val width = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
    val height = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
    if (width <= 0 || height <= 0 || width.toLong() * height > MAX_FALLBACK_PIXELS) return null
    val frame = getFrameAtTime(timeMicros, option) ?: return null
    val edge = maxOf(frame.width, frame.height)
    if (edge <= target) return frame
    val scale = target.toFloat() / edge
    return Bitmap.createScaledBitmap(
        frame,
        (frame.width * scale).toInt().coerceAtLeast(1),
        (frame.height * scale).toInt().coerceAtLeast(1),
        true,
    ).also { if (it !== frame) frame.recycle() }
}

private const val MAX_FALLBACK_PIXELS = 1920 * 1080
