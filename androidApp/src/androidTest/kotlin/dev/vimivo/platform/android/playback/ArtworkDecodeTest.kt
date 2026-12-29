package dev.vimivo.platform.android.playback

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class ArtworkDecodeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun largeCoversAreSampledForBytesAndFiles() {
        val image = Bitmap.createBitmap(4096, 1024, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream().also { image.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        image.recycle()
        val file = File.createTempFile("artwork", ".png", context.cacheDir)
        try {
            file.writeBytes(bytes)
            VimivoNotificationBitmapLoader(context).use { loader ->
                val fromBytes = loader.decodeBitmap(bytes).get()
                val fromFile = loader.loadBitmap(Uri.fromFile(file)).get()
                for (bitmap in listOf(fromBytes, fromFile)) {
                    assertTrue(bitmap.width == 512 && bitmap.height == 128)
                }
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun oversizedLyricsAreRejected() {
        val file = File.createTempFile("large", ".lrc", context.cacheDir)
        try {
            file.writeText("[00:01]hello\n" + "x".repeat(1_048_576))
            val result = kotlinx.coroutines.runBlocking { LyricsRepository(context).load(Uri.fromFile(file)) }
            assertTrue(result.exceptionOrNull()?.message == "Lyrics file too large")
        } finally {
            file.delete()
        }
    }
}
