package dev.vimivo.desktop.playback

import dev.vimivo.core.model.MediaId
import dev.vimivo.core.model.MediaItem
import dev.vimivo.core.model.MediaKind
import dev.vimivo.playback.SupportLevel
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MpvPlayerEngineTest {
    @Test
    fun onlyAnOrderedActiveLoopSchedulesAWrap() {
        val range = dev.vimivo.playback.ABRepeatRange(1_000, 2_500, enabled = true)
        assertEquals(20L, range.remainingAt(2_480))
        assertEquals(0L, range.remainingAt(2_500))
        assertEquals(-438L, range.remainingAt(2_938))
        assertEquals(null, range.copy(enabled = false).remainingAt(2_500))
        assertEquals(null, range.copy(pointB = 500).remainingAt(2_500))
    }

    @Test
    fun cacheEndIsAbsoluteAndStaleSamplesCannotMoveBehindPlayback() {
        assertEquals(7_000L, bufferedEnd(4_000, 7_000, 10_000))
        assertEquals(10_000L, bufferedEnd(4_000, 12_000, 10_000))
        assertEquals(4_000L, bufferedEnd(4_000, 2_000, null))
        assertEquals(4_000L, bufferedEnd(4_000, null, null))
    }

    @Test
    fun reportsSupportedDesktopSourcesWithoutLoadingNativeLibrary() {
        val engine = MpvPlayerEngine()
        try {
            assertEquals(SupportLevel.PREFERRED, engine.supportFor(media("file:///tmp/song.flac")))
            assertEquals(SupportLevel.PREFERRED, engine.supportFor(media("https://example.test/video.mkv")))
            assertEquals(SupportLevel.PREFERRED, engine.supportFor(media("rtsp://camera.test/live")))
            assertEquals(SupportLevel.UNSUPPORTED, engine.supportFor(media("content://android-only/item")))
        } finally {
            engine.close()
        }
    }

    @Test
    fun handsLocalFilesToLibmpvAsPathsWhateverTheUriForm() {
        val file = Files.createTempFile("vimivo track", ".mp3").toFile().apply { deleteOnExit() }

        // File.toURI() yields file:/path, which libmpv cannot open; Path.toUri() yields file:///path.
        assertEquals(file.path, MpvPlayerEngine.mpvTarget(file.toURI().toString()))
        assertEquals(file.path, MpvPlayerEngine.mpvTarget(file.toPath().toUri().toString()))
    }

    @Test
    fun leavesNetworkUrlsUntouchedAndRejectsMalformedFileUris() {
        assertEquals("https://example.test/a b.m3u8", MpvPlayerEngine.mpvTarget("https://example.test/a b.m3u8"))
        assertFailsWith<IllegalArgumentException> { MpvPlayerEngine.mpvTarget("file:song.mp3") }
    }

    private fun media(uri: String) = MediaItem(MediaId(uri), uri, uri, MediaKind.STREAM)

    @Test
    fun aspectPresetsMapToValuesLibmpvAccepts() {
        assertEquals("-1", MpvPlayerEngine.mpvAspectOverride(dev.vimivo.playback.VideoAspectRatio.FILL))
        assertEquals("16:9", MpvPlayerEngine.mpvAspectOverride(dev.vimivo.playback.VideoAspectRatio.RATIO_16_9))
    }
}
