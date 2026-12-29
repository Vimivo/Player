@file:Suppress(
    "ArgumentListWrapping",
    "CyclomaticComplexMethod",
    "ImplicitDefaultLocale",
    "MaximumLineLength",
    "MaxLineLength",
    "NoUnusedImports",
    "TooGenericExceptionCaught",
)

package dev.vimivo.platform.android.library

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CancellationException

object AndroidMediaConverter {
    /**
     * Extracts the primary audio track from a video without re-encoding (demuxing & remuxing),
     * ensuring fast lossless extraction to an .m4a / audio container.
     */
    suspend fun extractAudio(
        context: Context,
        videoUri: Uri,
        outputFileName: String = "extracted_${System.currentTimeMillis()}.m4a",
    ): Result<File> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, videoUri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("No audio track found in video.")
            val format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            val directory = outputDirectory(context)
            check(directory.isDirectory || directory.mkdirs()) { "Cannot create audio folder" }
            val file = reserveFile(directory, outputFileName)
            var complete = false
            try {
                writeAudio(extractor, format, file)
                complete = true
                Result.success(file)
            } finally {
                if (!complete && !file.delete()) android.util.Log.w("Vimivo", "Incomplete audio export could not be removed")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        } finally {
            extractor.release()
        }
    }

    internal fun outputDirectory(context: Context) =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "extracted_audio")

    private fun reserveFile(directory: File, requested: String): File {
        val base = requested.replace(Regex("(?i)[.]m4a$"), "")
            .replace(Regex("""[^\p{L}\p{M}\p{N} ._-]"""), "_")
            .trim(' ', '.').take(72).ifBlank { "Audio" }
        var number = 1
        while (true) {
            val suffix = if (number == 1) "" else " ($number)"
            val file = File(directory, "$base$suffix.m4a")
            if (file.createNewFile()) return file
            number++
        }
    }

    private suspend fun writeAudio(extractor: MediaExtractor, format: MediaFormat, file: File) {
        val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            val track = muxer.addTrack(format)
            muxer.start()
            val requested = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0
            val buffer = ByteBuffer.allocateDirect(requested.coerceIn(MIN_BYTES, MAX_BYTES))
            val info = MediaCodec.BufferInfo()
            var written = false
            while (true) {
                currentCoroutineContext().ensureActive()
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val flags = extractor.sampleFlags
                require(flags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED == 0) { "Encrypted audio is unsupported" }
                val key = if (flags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                val partial = if (flags and MediaExtractor.SAMPLE_FLAG_PARTIAL_FRAME != 0) MediaCodec.BUFFER_FLAG_PARTIAL_FRAME else 0
                info.set(0, size, extractor.sampleTime, key or partial)
                muxer.writeSampleData(track, buffer, info)
                written = true
                extractor.advance()
            }
            check(written) { "Empty audio track" }
            muxer.stop()
        } finally {
            muxer.release()
        }
    }

    private const val MIN_BYTES = 256 * 1024
    private const val MAX_BYTES = 4 * 1024 * 1024
}

/** Wi-Fi share for the phone: files sent from a browser on the same network land in the device's media library. */
class AndroidWifiTransferServer(context: Context, onReceived: (String) -> Unit) {
    private val server = LanUploadServer(
        sink = MediaStoreUploadSink(context.applicationContext, onReceived),
        logWarning = { message, error -> android.util.Log.w("VimivoWifiTransfer", message, error) },
    )

    /** Address (with the session key) to open in the other device's browser; null while not running. */
    val url: String? get() = server.url
    val startError: String? get() = server.startError

    fun start() = server.start()
    fun stop() = server.stop()
}

/**
 * Saves received media through MediaStore (Movies/Vimivo, Music/Vimivo) so it needs no storage permission and
 * appears in the library on its own. Below Android 10 it falls back to the app's own media folders.
 */
internal class MediaStoreUploadSink(
    private val context: Context,
    private val onReceived: (String) -> Unit,
) : UploadSink {
    override fun save(name: String, mimeType: String, length: Long, body: java.io.InputStream): String? {
        val isVideo = mimeType.startsWith("video/")
        val saved = try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                saveToMediaStore(name, mimeType, length, isVideo, body)
            } else {
                saveToAppFolder(name, length, isVideo, body)
            }
        } catch (e: java.io.IOException) {
            android.util.Log.w("VimivoWifiTransfer", "Could not save received file", e)
            null
        }
        if (saved != null) onReceived(saved)
        return saved
    }

    @android.annotation.SuppressLint("InlinedApi")
    private fun saveToMediaStore(name: String, mimeType: String, length: Long, isVideo: Boolean, body: java.io.InputStream): String? {
        val resolver = context.contentResolver
        val collection = if (isVideo) {
            android.provider.MediaStore.Video.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            android.provider.MediaStore.Audio.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val folder = if (isVideo) android.os.Environment.DIRECTORY_MOVIES else android.os.Environment.DIRECTORY_MUSIC
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "$folder/Vimivo")
            put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return null
        val complete = try {
            val out = resolver.openOutputStream(uri) ?: throw java.io.IOException("No output stream")
            out.use { body.copyTo(it) == length }
        } catch (e: java.io.IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
        if (!complete) {
            resolver.delete(uri, null, null)
            return null
        }
        resolver.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return name
    }

    private fun saveToAppFolder(name: String, length: Long, isVideo: Boolean, body: java.io.InputStream): String? {
        val type = if (isVideo) android.os.Environment.DIRECTORY_MOVIES else android.os.Environment.DIRECTORY_MUSIC
        val dir = File(context.getExternalFilesDir(type) ?: context.filesDir, "Vimivo").apply { mkdirs() }
        var target = File(dir, name)
        var n = 1
        while (target.exists()) target = File(dir, "${name.substringBeforeLast('.')} (${n++}).${name.substringAfterLast('.', "")}")
        val complete = target.outputStream().use { body.copyTo(it) == length }
        if (!complete) {
            target.delete()
            return null
        }
        return target.name
    }
}

object AndroidRingtoneHelper {
    /**
     * Sets the specified audio URI as the default phone ringtone.
     * On Android 6.0+, prompts for WRITE_SETTINGS permission if not already granted.
     */
    fun setAsRingtone(context: Context, uri: Uri): Result<Boolean> {
        return runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                if (!android.provider.Settings.System.canWrite(context)) {
                    val intent = android.content.Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                        data = Uri.parse("package:" + context.packageName)
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    return Result.success(false)
                }
            }
            android.media.RingtoneManager.setActualDefaultRingtoneUri(
                context,
                android.media.RingtoneManager.TYPE_RINGTONE,
                uri,
            )
            true
        }
    }
}
