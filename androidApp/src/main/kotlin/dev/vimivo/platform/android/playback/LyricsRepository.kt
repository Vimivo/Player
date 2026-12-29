@file:Suppress("MaximumLineLength", "MaxLineLength")

package dev.vimivo.platform.android.playback

import android.content.Context
import android.net.Uri
import dev.vimivo.core.lyrics.LrcLyricsParser
import dev.vimivo.core.lyrics.LyricsDocument
import dev.vimivo.core.lyrics.LyricsSidecar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_LYRICS_CHARS = 1_048_576

class LyricsRepository(private val context: Context) {
    suspend fun load(uri: Uri): Result<LyricsDocument> = runCatching {
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val text = StringBuilder()
                val buffer = CharArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    require(text.length + count <= MAX_LYRICS_CHARS) { "Lyrics file too large" }
                    text.append(buffer, 0, count)
                }
                text.toString()
            }
                ?: error("The lyrics file cannot be opened")
            val lyrics = LrcLyricsParser.parse(text, uri.toString())
            require(lyrics.lines.isNotEmpty()) { "No readable lyrics were found" }
            lyrics
        }
    }

    suspend fun autoDetect(mediaUri: Uri): LyricsDocument? = withContext(Dispatchers.IO) {
        when (mediaUri.scheme) {
            "file" -> detectSiblingFile(java.io.File(mediaUri.path ?: return@withContext null))
            "content" -> detectContentMediaFile(mediaUri)?.let { detectSiblingFile(it) }
            else -> null
        }
    }

    private suspend fun detectSiblingFile(media: java.io.File): LyricsDocument? {
        val folder = media.parentFile ?: return null
        val chosen = LyricsSidecar.best(media.name, folder.list()?.toList().orEmpty()) ?: return null
        val candidate = java.io.File(folder, chosen)
        return load(Uri.fromFile(candidate)).getOrNull()
    }

    private fun detectContentMediaFile(mediaUri: Uri): java.io.File? = runCatching {
        context.contentResolver.query(
            mediaUri,
            arrayOf(android.provider.MediaStore.MediaColumns.DATA),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val path = cursor.getString(0)
                if (!path.isNullOrBlank()) java.io.File(path).takeIf(java.io.File::exists) else null
            } else {
                null
            }
        }
    }.getOrNull()
}
