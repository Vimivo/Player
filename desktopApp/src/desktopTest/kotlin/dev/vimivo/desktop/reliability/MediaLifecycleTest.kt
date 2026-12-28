package dev.vimivo.desktop.reliability

import com.sun.management.UnixOperatingSystemMXBean
import dev.vimivo.core.model.MediaId
import dev.vimivo.core.model.MediaItem
import dev.vimivo.core.model.MediaKind
import dev.vimivo.desktop.playback.MpvNative
import dev.vimivo.desktop.playback.MpvPlayerEngine
import dev.vimivo.playback.PlaybackStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertNull

/** A fresh native context per clip. This headless check does not exercise a window or GPU. */
class MediaLifecycleTest {
    @Test
    fun openPlayCloseRealMedia() = runBlocking {
        val requested = System.getenv("VIMIVO_LIFECYCLE_ROUNDS")
        if (requested == null && runCatching { MpvNative.load() }.isFailure) return@runBlocking
        val rounds = requested?.toInt() ?: 2
        require(rounds >= 2)
        val clips = listOf("track2_lunar.mp3" to MediaKind.AUDIO, "video_landscape.mp4" to MediaKind.VIDEO)
        val unix = ManagementFactory.getOperatingSystemMXBean() as? UnixOperatingSystemMXBean
        val threads = ManagementFactory.getThreadMXBean()
        repeat(rounds) { index ->
            val (name, kind) = clips[index % clips.size]
            val file = File("../testmedia", name)
            check(file.isFile) { "Missing lifecycle fixture: $name" }
            val uri = file.toURI().toString()
            val engine = MpvPlayerEngine()
            engine.use {
                it.open(MediaItem(MediaId(uri), uri, name, kind)).getOrThrow()
                it.setVolume(0f).getOrThrow()
                it.play().getOrThrow()
                withTimeout(START_TIMEOUT) {
                    it.state.first { state -> state.status == PlaybackStatus.Playing && state.positionMillis > 0 }
                }
            }
            assertNull(engine.state.value.media)
            if ((index + 1) % SAMPLE_INTERVAL == 0) {
                delay(SETTLE_MILLIS)
                println("VIMIVO_LIFECYCLE ${index + 1} ${threads.threadCount} ${unix?.openFileDescriptorCount}")
            }
        }
    }

    private companion object {
        const val START_TIMEOUT = 15_000L
        const val SAMPLE_INTERVAL = 10
        const val SETTLE_MILLIS = 250L
    }
}
