package dev.vimivo.platform.android.playback

import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import dev.vimivo.platform.android.library.AndroidMediaConverter
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioExportTest {
    @Test
    fun duplicateNamesPreserveFirstAudioAndUnicode() = runBlocking {
        val runner = InstrumentationRegistry.getInstrumentation()
        val app = runner.targetContext
        val source = File.createTempFile("export", ".mp4", app.cacheDir)
        val created = mutableListOf<File>()
        try {
            runner.context.assets.open("media/video_landscape.mp4").use { input ->
                source.outputStream().use { input.copyTo(it) }
            }
            repeat(2) {
                val file = AndroidMediaConverter.extractAudio(app, Uri.fromFile(source), "নদী ${source.name}.m4a").getOrThrow()
                created.add(file)
                assertTrue(file.name.startsWith("নদী "))
            }
            assertTrue(created.first() != created.last())
            val reader = MediaExtractor()
            try {
                reader.setDataSource(created.first().absolutePath)
                assertEquals(1, reader.trackCount)
                assertEquals("audio/mp4a-latm", reader.getTrackFormat(0).getString(MediaFormat.KEY_MIME))
                reader.selectTrack(0)
                // The AAC fixture has one priming packet at -23.22 ms. Check real data and progress.
                val buffer = java.nio.ByteBuffer.allocateDirect(64 * 1024)
                val firstTime = reader.sampleTime
                assertTrue(reader.readSampleData(buffer, 0) > 0)
                assertTrue(reader.advance())
                assertTrue(reader.sampleTime > firstTime)
                assertTrue(reader.sampleTime >= 0)
                assertTrue(reader.getTrackFormat(0).getLong(MediaFormat.KEY_DURATION) > 4_000_000)
            } finally {
                reader.release()
            }
        } finally {
            source.delete()
            created.forEach { it.delete() }
        }
    }
}
